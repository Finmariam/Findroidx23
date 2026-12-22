
package com.findroid.x23

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.openwakeword.OpenWakeWord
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
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private var detector: OpenWakeWord? = null
    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var tts: TextToSpeech? = null

    @Volatile private var running = false
    @Volatile private var processingCommand = false
    @Volatile private var resultHandled = false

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
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED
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
                if (running) {
                    startWakeWord()
                }
            }

        } catch (e: Exception) {
            handler.post {
                updateNotification("Voice setup failed: ${e.message}")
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
            throw Exception("Model download failed: ${connection.responseCode}")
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

    private fun testMicrophone() {
        val bufferSize = AudioRecord.getMinBufferSize(
            16000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (bufferSize <= 0) {
            throw Exception("Invalid microphone buffer: $bufferSize")
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            16000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(bufferSize, 5120)
        )

        try {
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                throw Exception("Microphone could not initialise")
            }

            recorder.startRecording()

            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw Exception("Microphone failed to start")
            }

            val buffer = ShortArray(1280)
            val count = recorder.read(buffer, 0, buffer.size)

            if (count <= 0) {
                throw Exception("No microphone audio received: $count")
            }

        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }
    }

    private fun startWakeWord() {
        if (!running || processingCommand) return

        executor.execute {
            try {
                updateNotification("Testing microphone")

                testMicrophone()

                handler.post {
                    if (!running || processingCommand) return@post

                    try {
                        detector?.stop()
                        detector?.release()

                        detector = OpenWakeWord.Builder(this)
                            .setModel(
                                OpenWakeWord.BuiltInModel.HEY_JARVIS
                            )
                            .setThreshold(0.35f)
                            .setDebounceMs(1500L)
                            .build()

                        detector?.start { score ->
                            if (
                                running &&
                                !processingCommand &&
                                score >= 0.35f
                            ) {
                                processingCommand = true
                                resultHandled = false

                                detector?.stop()

                                updateNotification(
                                    "Jarvis detected. Speak now."
                                )

                                speak(
                                    "Yes, I am listening.",
                                    false
                                )

                                handler.postDelayed({
                                    startCommandRecognition()
                                }, 1500)
                            }
                        }

                        updateNotification(
                            "Wake detector started. Say Hey Jarvis."
                        )

                    } catch (e: Exception) {
                        updateNotification(
                            "Wake engine error: ${e.message}"
                        )
                    }
                }

            } catch (e: Exception) {
                handler.post {
                    updateNotification(
                        "Microphone test failed: ${e.message}"
                    )
                }
            }
        }
    }

    private fun startCommandRecognition() {
        if (!running) return

        try {
            val activeModel = model
                ?: throw Exception("Speech model unavailable")

            resultHandled = false

            val recognizer = Recognizer(activeModel, 16000.0f)

            speechService?.stop()
            speechService?.shutdown()

            speechService = SpeechService(recognizer, 16000.0f)
            speechService?.startListening(this)

            updateNotification("Listening for your command")

        } catch (e: Exception) {
            processingCommand = false
            updateNotification("Recognition error: ${e.message}")
            startWakeWord()
        }
    }

    override fun onResult(hypothesis: String?) {
        handleRecognizedText(hypothesis)
    }

    override fun onPartialResult(hypothesis: String?) {
    }

    override fun onFinalResult(hypothesis: String?) {
        handleRecognizedText(hypothesis)
    }

    private fun handleRecognizedText(hypothesis: String?) {
        if (!running || !processingCommand || resultHandled) return

        resultHandled = true

        handler.post {
            if (!running) return@post

            try {
                speechService?.stop()
                speechService?.shutdown()
                speechService = null

                val command = JSONObject(hypothesis ?: "{}")
                    .optString("text", "")
                    .lowercase(Locale.US)
                    .trim()

                processCommand(command)

            } catch (e: Exception) {
                processingCommand = false
                if (running) startWakeWord()
            }
        }
    }

    override fun onError(exception: Exception?) {
        handler.post {
            speechService?.stop()
            speechService?.shutdown()
            speechService = null

            processingCommand = false
            resultHandled = false

            if (running) {
                updateNotification("Recognition error. Listening again.")
                startWakeWord()
            }
        }
    }

    override fun onTimeout() {
        handler.post {
            speechService?.stop()
            speechService?.shutdown()
            speechService = null

            processingCommand = false
            resultHandled = false

            if (running) {
                updateNotification("No command heard. Listening again.")
                startWakeWord()
            }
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
                handler.postDelayed({ stopAssistant() }, 1200)
            }

            command.contains("open settings") -> {
                speak("Opening settings.", true)
                handler.postDelayed({
                    startActivity(
                        Intent(android.provider.Settings.ACTION_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }, 500)
            }

            command.startsWith("open ") -> {
                launchApp(command.removePrefix("open ").trim())
            }

            command.contains("hello") ||
                command.contains("hi jarvis") -> {
                speak("Hello. FINDROID X23 is online.", true)
            }

            command.contains("time") -> {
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
            val intent = Intent(Intent.ACTION_MAIN)
            intent.addCategory(Intent.CATEGORY_LAUNCHER)

            val apps = pm.queryIntentActivities(intent, 0)

            val match = apps.firstOrNull {
                it.loadLabel(pm).toString()
                    .lowercase(Locale.US)
                    .contains(name)
            }

            if (match == null) {
                speak("I could not find $name.", true)
                return
            }

            val packageName = match.activityInfo.packageName
            val launch = pm.getLaunchIntentForPackage(packageName)

            if (launch == null) {
                speak("I cannot open that application.", true)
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

    private fun speak(message: String, resumeListening: Boolean) {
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

                            if (running) {
                                startWakeWord()
                            }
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

        try {
            detector?.stop()
            detector?.release()
            detector = null

            speechService?.stop()
            speechService?.shutdown()
            speechService = null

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

        try {
            detector?.stop()
            detector?.release()

            speechService?.stop()
            speechService?.shutdown()

            tts?.stop()
            tts?.shutdown()

            model?.close()

        } catch (_: Exception) {
        }

        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
