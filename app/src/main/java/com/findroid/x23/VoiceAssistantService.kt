
package com.findroid.x23

import android.app.*
import android.content.*
import android.net.Uri
import android.provider.ContactsContract
import android.content.pm.PackageManager
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.RecognitionListener
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.zip.ZipInputStream
import java.util.concurrent.Executors

class VoiceAssistantService : Service(), RecognitionListener {

    companion object {
        const val ACTION_START = "com.findroid.x23.VOICE_START"
        const val ACTION_STOP = "com.findroid.x23.VOICE_STOP"
        private const val CHANNEL = "findroid_voice"
        private const val NOTIFICATION_ID = 2301

        private const val WAKE_GRAMMAR =
            """["hey jarvis","hey jervis","hey javris","hey javrus","hey jarvus","hey charvis","hey service","hey drivers","hey jarvis please","a jarvis"]"""
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var tts: TextToSpeech? = null

    @Volatile private var running = false
    @Volatile private var processingCommand = false
    @Volatile private var resultHandled = false
    @Volatile private var wakeMode = false

    private var ttsReady = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.language = Locale.US
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopAssistant()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, notification())

        if (!running) {
            running = true
            updateNotification("Preparing voice engine")

            executor.execute {
                prepareEngine()
            }
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL,
                "FINDROID Voice Assistant",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description = "Voice assistant status"

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun stopPendingIntent(): PendingIntent {
        val intent = Intent(this, VoiceAssistantService::class.java)
        intent.action = ACTION_STOP

        return PendingIntent.getService(
            this,
            2302,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notification(
        message: String = "Voice assistant is active"
    ): Notification {

        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("FINDROID X23")
            .setContentText(message)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        this,
                        android.R.drawable.ic_media_pause
                    ),
                    "STOP LISTENING",
                    stopPendingIntent()
                ).build()
            )
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, notification(message))
    }

    private fun prepareEngine() {
        try {
            if (checkSelfPermission(
                    android.Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                throw Exception("Microphone permission is missing")
            }

            val directory = File(
                filesDir,
                "vosk-model-small-en-us-0.15"
            )

            if (!File(directory, "am").exists()) {
                downloadAndExtractModel(directory)
            }

            if (!running) return

            model = Model(directory.absolutePath)

            handler.post {
                if (running) startWakeWord()
            }

        } catch (e: Exception) {
            handler.post {
                updateNotification(
                    "Voice setup failed: ${e.message}"
                )
            }
        }
    }

    private fun downloadAndExtractModel(destination: File) {
        val zipFile = File(filesDir, "vosk-model.zip")

        val url = URL(
            "https://alphacephei.com/vosk/models/" +
                "vosk-model-small-en-us-0.15.zip"
        )

        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 30000
        connection.readTimeout = 120000
        connection.connect()

        if (connection.responseCode != 200) {
            throw Exception(
                "Model download failed: ${connection.responseCode}"
            )
        }

        connection.inputStream.use { input ->
            FileOutputStream(zipFile).use { output ->
                input.copyTo(output)
            }
        }

        connection.disconnect()

        val root = File(filesDir, "vosk-extract")
        root.deleteRecursively()
        root.mkdirs()

        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry

            while (entry != null) {
                val out = File(root, entry.name)

                if (!out.canonicalPath.startsWith(
                        root.canonicalPath + File.separator
                    )
                ) {
                    throw Exception("Invalid model archive")
                }

                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { file ->
                        zip.copyTo(file)
                    }
                }

                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val found = root.walkTopDown().firstOrNull {
            it.isDirectory &&
                File(it, "am").exists() &&
                File(it, "conf").exists()
        } ?: throw Exception("Model files are incomplete")

        destination.deleteRecursively()
        found.copyRecursively(destination, overwrite = true)

        zipFile.delete()
        root.deleteRecursively()
    }

    private fun stopCurrentSpeechService() {
        val oldService = speechService
        speechService = null

        try {
            oldService?.stop()
            oldService?.shutdown()
        } catch (_: Exception) {
        }
    }

    private fun startWakeWord() {
        if (!running || processingCommand) return

        wakeMode = true
        resultHandled = false

        try {
            stopCurrentSpeechService()

            val activeModel = model
                ?: throw Exception("Speech model unavailable")

            val recognizer = try {
                Recognizer(
                    activeModel,
                    16000.0f,
                    WAKE_GRAMMAR
                )
            } catch (_: Exception) {
                Recognizer(activeModel, 16000.0f)
            }

            speechService = SpeechService(
                recognizer,
                16000.0f
            )

            speechService?.startListening(this)

            updateNotification("Listening for Hey Jarvis")

        } catch (e: Exception) {
            wakeMode = false

            updateNotification(
                "Wake listening error: ${e.message}"
            )

            handler.postDelayed({
                if (running && !processingCommand) {
                    startWakeWord()
                }
            }, 3000)
        }
    }

    private fun checkWakePhrase(text: String?) {
        if (!running || !wakeMode || processingCommand) return

        val spoken = text
            ?.lowercase(Locale.US)
            ?.replace(Regex("[^a-z ]"), " ")
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?: return

        if (spoken.isBlank() || spoken.split(" ").all { it == "unk" }) return

        updateNotification("Hearing: $spoken")

        val wakePhrases = listOf(
            "hey jarvis",
            "hey jervis",
            "hey javris",
            "hey javrus",
            "hey jarvus",
            "hey charvis",
            "hey service",
            "hey drivers",
            "hey jarvis please",
            "a jarvis"
        )

        if (wakePhrases.any { spoken.contains(it) }) {
            triggerWakeWord()
        }
    }

    private fun triggerWakeWord() {
        if (!running || !wakeMode || processingCommand) return

        processingCommand = true
        wakeMode = false
        resultHandled = false

        stopCurrentSpeechService()

        updateNotification(
            "Jarvis detected. Preparing command listening."
        )

        speak("Yes, I am listening.", false)

        handler.postDelayed({
            if (running && processingCommand) {
                startCommandRecognition()
            }
        }, 1800)
    }

    private fun startCommandRecognition() {
        if (!running) return

        try {
            wakeMode = false
            stopCurrentSpeechService()

            val activeModel = model
                ?: throw Exception("Speech model unavailable")

            resultHandled = false

            val recognizer = Recognizer(activeModel, 16000.0f)

            speechService = SpeechService(
                recognizer,
                16000.0f
            )

            speechService?.startListening(this)

            updateNotification("Listening for your command")

        } catch (e: Exception) {
            processingCommand = false

            updateNotification(
                "Recognition error: ${e.message}"
            )

            startWakeWord()
        }
    }

    override fun onPartialResult(hypothesis: String?) {
        if (wakeMode) {
            try {
                val partial = JSONObject(
                    hypothesis ?: "{}"
                ).optString("partial", "")

                checkWakePhrase(partial)
            } catch (_: Exception) {
            }
        }
    }

    override fun onResult(hypothesis: String?) {
        if (wakeMode) {
            try {
                val text = JSONObject(
                    hypothesis ?: "{}"
                ).optString("text", "")

                checkWakePhrase(text)
            } catch (_: Exception) {
            }
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        if (wakeMode) {
            try {
                val text = JSONObject(
                    hypothesis ?: "{}"
                ).optString("text", "")

                checkWakePhrase(text)
            } catch (_: Exception) {
            }
        } else {
            handleRecognizedText(hypothesis)
        }
    }

    private fun handleRecognizedText(hypothesis: String?) {
        if (!running || !processingCommand || resultHandled) return

        val rawCommand = try {
            JSONObject(hypothesis ?: "{}")
                .optString("text", "")
                .lowercase(Locale.US)
                .replace(Regex("[^a-z ]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        } catch (_: Exception) {
            ""
        }

        if (rawCommand.isBlank() ||
            rawCommand.split(" ").all { it == "unk" }) {
            stopCurrentSpeechService()
            processingCommand = false
            resultHandled = true
            handler.postDelayed({
                if (running) startWakeWord()
            }, 500)
            return
        }

        resultHandled = true

        handler.post {
            if (!running) return@post

            try {
                stopCurrentSpeechService()

                if (isWakePhrase(rawCommand)) {
                    processingCommand = true
                    wakeMode = false

                    updateNotification("Jarvis detected. Listening.")

                    speak("Yes, I am listening.", false)

                    handler.postDelayed({
                        if (running && processingCommand) {
                            startCommandRecognition()
                        }
                    }, 1800)

                    return@post
                }

                val command = rawCommand.replace(
                    Regex(
                        "^(hey )?(jarvis|jervis|javris|javrus|jarvus|charvis|service|drivers|jaws|a jarvis)\\b\\s*"
                    ),
                    ""
                ).trim()

                if (command.isBlank()) {
                    processingCommand = false
                    startWakeWord()
                    return@post
                }

                processCommand(command)

            } catch (e: Exception) {
                processingCommand = false
                if (running) startWakeWord()
            }
        }
    }

    private fun isWakePhrase(text: String): Boolean {
        val phrases = listOf(
            "hey jarvis",
            "hey jervis",
            "hey javris",
            "hey javrus",
            "hey jarvus",
            "hey charvis",
            "hey service",
            "hey drivers",
            "a jarvis"
        )

        return phrases.any {
            text == it || text.startsWith("$it ")
        }
    }

    override fun onError(exception: Exception?) {
        handler.post {
            stopCurrentSpeechService()

            if (!running) return@post

            processingCommand = false
            resultHandled = false
            wakeMode = false

            updateNotification(
                "Voice recognition error. Restarting."
            )

            handler.postDelayed({
                if (running) startWakeWord()
            }, 1000)
        }
    }

    override fun onTimeout() {
        handler.post {
            stopCurrentSpeechService()

            if (!running) return@post

            processingCommand = false
            resultHandled = false
            wakeMode = false

            updateNotification(
                "No speech detected. Listening again."
            )

            startWakeWord()
        }
    }

    private fun callContact(name: String) {
        try {
            if (checkSelfPermission(
                    android.Manifest.permission.READ_CONTACTS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                speak("Please allow contacts permission first.", true)
                return
            }

            val cursor = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )

            var contactName: String? = null
            var phoneNumber: String? = null

            cursor?.use {
                while (it.moveToNext()) {
                    val savedName = it.getString(0) ?: continue
                    val savedNumber = it.getString(1) ?: continue

                    if (savedName.equals(name, ignoreCase = true)) {
                        contactName = savedName
                        phoneNumber = savedNumber
                        break
                    }

                    if (
                        contactName == null &&
                        savedName.contains(name, ignoreCase = true)
                    ) {
                        contactName = savedName
                        phoneNumber = savedNumber
                    }
                }
            }

            val numberToDial = phoneNumber

            if (numberToDial.isNullOrBlank()) {
                speak("I could not find $name in your contacts.", true)
                return
            }

            speak(
                "Opening the dialer for $contactName. Review the number and tap call.",
                true
            )

            handler.postDelayed({
                if (running) {
                    val dialIntent = Intent(
                        Intent.ACTION_DIAL,
                        Uri.fromParts("tel", numberToDial, null)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                    startActivity(dialIntent)
                }
            }, 1800)

        } catch (e: Exception) {
            speak("I could not access that contact.", true)
        }
    }

    private fun processCommand(command: String) {
        if (command.isBlank()) {
            speak("I did not hear a command.", true)
            return
        }

        updateNotification("Command: $command")

        when {
            command.contains("stop listening") ||
                command.contains("turn off voice") -> {

                speak("Voice assistant stopping.", false)

                handler.postDelayed({
                    stopAssistant()
                }, 1200)
            }

            command.contains("open settings") -> {
                speak("Opening settings.", true)

                handler.postDelayed({
                    startActivity(
                        Intent(
                            android.provider.Settings.ACTION_SETTINGS
                        ).addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK
                        )
                    )
                }, 500)
            }

            command.startsWith("call ") ||
                command.startsWith("phone ") ||
                command.startsWith("dial ") -> {

                val name = command.substringAfter(" ").trim()

                if (name.isBlank()) {
                    speak("Please say the contact name.", true)
                } else {
                    callContact(name)
                }
            }

            command.startsWith("open ") ||
                command.startsWith("launch ") ||
                command.startsWith("start ") ||
                command.startsWith("run ") ||
                command.startsWith("go to ") ||
                command.startsWith("switch to ") -> {

                val appName = command.replace(
                    Regex("^(open|launch|start|run|go to|switch to)\\s+"),
                    ""
                ).trim()
                    .removePrefix("the ")
                    .removeSuffix(" application")
                    .removeSuffix(" app")
                    .trim()

                launchApp(appName)
            }

            command.contains("hello") ||
                command.contains("hi jarvis") -> {

                speak(
                    "Hello. FINDROID X23 is online.",
                    true
                )
            }

            command.contains("time") ||
                command.contains("what time") -> {

                val time = java.text.SimpleDateFormat(
                    "h:mm a",
                    Locale.getDefault()
                ).format(java.util.Date())

                speak("The time is $time.", true)
            }

            command.contains("battery") -> {
                val battery = registerReceiver(
                    null,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                )

                val level = battery?.getIntExtra(
                    BatteryManager.EXTRA_LEVEL,
                    -1
                ) ?: -1

                speak(
                    if (level >= 0) {
                        "Battery level is $level percent."
                    } else {
                        "Battery information is unavailable."
                    },
                    true
                )
            }

            else -> {
                speak(
                    "I heard $command. I do not have an action for that command yet.",
                    true
                )
            }
        }
    }

    private fun launchApp(name: String) {
        try {
            val pm = packageManager

            val normalized = name.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .replace("whats app", "whatsapp")
                .replace("tik tok", "tiktok")
                .replace("you tube", "youtube")

            if (normalized.isBlank()) {
                speak("Please say the application name.", true)
                return
            }

            val preferredPackage = when (normalized) {
                "whatsapp",
                "whatsapp business" -> "com.whatsapp.w4b"
                else -> null
            }

            val launch = if (preferredPackage != null) {
                pm.getLaunchIntentForPackage(preferredPackage)
            } else {
                val intent = Intent(Intent.ACTION_MAIN)
                intent.addCategory(Intent.CATEGORY_LAUNCHER)

                val apps = pm.queryIntentActivities(intent, 0)

                val matches = apps.mapNotNull { info ->
                    val label = info.loadLabel(pm).toString()
                        .lowercase(Locale.US)
                        .replace(Regex("[^a-z0-9 ]"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()

                    Triple(info, label, info.activityInfo.packageName)
                }

                val match = matches.firstOrNull {
                    it.second == normalized
                } ?: matches.firstOrNull {
                    it.second.startsWith("$normalized ")
                } ?: matches.firstOrNull {
                    it.second.contains(normalized)
                }

                match?.let {
                    pm.getLaunchIntentForPackage(it.third)
                }
            }

            if (launch == null) {
                speak("I could not find $name.", true)
                return
            }

            speak("Opening $name.", true)

            handler.postDelayed({
                if (running) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                }
            }, 700)

        } catch (e: Exception) {
            speak("I could not open that application.", true)
        }
    }

    private fun speak(
        message: String,
        resumeListening: Boolean
    ) {
        if (!running) return

        if (!ttsReady || tts == null) {
            if (resumeListening) {
                handler.postDelayed({
                    processingCommand = false
                    if (running) startWakeWord()
                }, 1500)
            }
            return
        }

        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(id: String?) {
                }

                override fun onDone(id: String?) {
                    if (resumeListening) {
                        handler.post {
                            processingCommand = false
                            resultHandled = false

                            if (running) startWakeWord()
                        }
                    }
                }

                override fun onError(id: String?) {
                    if (resumeListening) {
                        handler.post {
                            processingCommand = false
                            resultHandled = false

                            if (running) startWakeWord()
                        }
                    }
                }
            }
        )

        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "FINDROID_REPLY"
        )
    }

    private fun stopAssistant() {
        running = false
        processingCommand = false
        resultHandled = false
        wakeMode = false

        stopCurrentSpeechService()

        try {
            tts?.stop()
            model?.close()
            model = null
        } catch (_: Exception) {
        }

        stopForeground(true)
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        wakeMode = false

        stopCurrentSpeechService()

        try {
            tts?.stop()
            tts?.shutdown()

            model?.close()
            model = null
        } catch (_: Exception) {
        }

        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
