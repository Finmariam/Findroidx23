
package com.findroid.x23;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.Manifest;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.animation.ValueAnimator;
import android.view.*;
import android.view.animation.LinearInterpolator;
import android.widget.*;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.BufferedReader;
import java.io.FileReader;

public class MainActivity extends Activity {

    int blue = Color.rgb(0, 210, 255);
    TextView batteryText;

    private static final int VOICE_PERMISSION_CODE = 2305;
    private static final int CONTACT_PERMISSION_CODE = 2306;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installCrashRecorder();

        setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);

        getWindow().setStatusBarColor(Color.rgb(1, 5, 15));
        getWindow().setNavigationBarColor(Color.rgb(1, 5, 15));

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.rgb(1, 5, 15));

        screen.addView(new HolographicBackground(this),
                new FrameLayout.LayoutParams(-1, -1));

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(20), dp(8), dp(20), dp(6));

        screen.addView(main,
                new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView brand = text("FINDROID", 21,
                Color.WHITE, true);
        top.addView(brand);

        TextView version = text(" X23", 16,
                blue, true);
        top.addView(version);

        View spacer = new View(this);
        top.addView(spacer,
                new LinearLayout.LayoutParams(0, 1, 1));

        TextView status = text(
                "● SYSTEM ONLINE", 11,
                Color.rgb(0, 245, 180), true);
        top.addView(status);

        main.addView(top,
                new LinearLayout.LayoutParams(-1, dp(42)));

        View divider = new View(this);
        divider.setBackgroundColor(
                Color.argb(100, 0, 190, 255));

        main.addView(divider,
                new LinearLayout.LayoutParams(-1, dp(1)));

        FrameLayout reactorArea = new FrameLayout(this);

        main.addView(reactorArea,
                new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout centre = new LinearLayout(this);
        centre.setGravity(Gravity.CENTER);
        centre.setOrientation(LinearLayout.VERTICAL);

        reactorArea.addView(centre,
                new FrameLayout.LayoutParams(-1, -1));

        TextView coreLabel = text(
                "X23  /  ENERGY CORE", 12,
                blue, true);
        coreLabel.setGravity(Gravity.CENTER);

        centre.addView(coreLabel);

        HolographicCoreView core =
                new HolographicCoreView(this);

        centre.addView(core,
                new LinearLayout.LayoutParams(-1, 0, 1));

        TextView wake = text(
                "HEY JARVIS", 16,
                Color.WHITE, true);
        wake.setGravity(Gravity.CENTER);

        centre.addView(wake);

        TextView voice = text(
                "VOICE ENGINE  /  STANDBY",
                9, Color.rgb(100, 180, 210), true);
        voice.setGravity(Gravity.CENTER);

        centre.addView(voice,
                new LinearLayout.LayoutParams(-1, dp(22)));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setOrientation(LinearLayout.HORIZONTAL);

        main.addView(controls,
                new LinearLayout.LayoutParams(-1, dp(49)));

        addControlButton(controls, "APPS",
                () -> showApps());

        addControlButton(controls, "SETTINGS",
                () -> openSettings());

        addControlButton(controls, "GESTURES",
                () -> openGestureControl());

        addControlButton(controls, "VOICE",
                () -> showVoiceInfo());

        addControlButton(controls, "ALERTS",
                () -> showNotificationInfo());

        addControlButton(controls, "BATTERY",
                () -> updateBattery());

        batteryText = text(
                "BATTERY: CHECKING", 9,
                Color.LTGRAY, true);

        main.addView(batteryText,
                new LinearLayout.LayoutParams(-1, dp(20)));

        updateBattery();

        setContentView(screen);
    }

    int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    TextView text(String value, int size,
                  int color, boolean bold) {

        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(null,
                bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    void addControlButton(LinearLayout parent,
                          String label, Runnable action) {

        TextView button = text(
                label, 9, Color.WHITE, true);

        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(5), dp(7), dp(5), dp(7));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(190, 5, 23, 46));
        bg.setCornerRadius(dp(9));
        bg.setStroke(dp(1),
                Color.argb(160, 0, 190, 255));

        button.setBackground(bg);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, dp(39), 1);

        params.setMargins(dp(3), 0, dp(3), 0);

        parent.addView(button, params);
        button.setOnClickListener(v -> action.run());
    }

    void installCrashRecorder() {
        Thread.setDefaultUncaughtExceptionHandler(
                (thread, error) -> {

            try {
                File file = new File(
                        getFilesDir(), "findroid_crash.txt");

                PrintWriter writer =
                        new PrintWriter(new FileWriter(file));

                error.printStackTrace(writer);
                writer.close();

            } catch (Exception ignored) {
            }

            android.os.Process.killProcess(
                    android.os.Process.myPid());

            System.exit(1);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        showCrashReport();
    }

    void showCrashReport() {
        File file = new File(
                getFilesDir(), "findroid_crash.txt");

        if (!file.exists()) return;

        try {
            BufferedReader reader =
                    new BufferedReader(new FileReader(file));

            StringBuilder report = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                report.append(line).append("\n");
            }

            reader.close();

            new AlertDialog.Builder(this)
                    .setTitle("FINDROID CRASH REPORT")
                    .setMessage(report.toString())
                    .setPositiveButton("CLOSE", null)
                    .show();

            file.delete();

        } catch (Exception e) {
            Toast.makeText(this,
                    "Could not read crash report",
                    Toast.LENGTH_LONG).show();
        }
    }

    void updateBattery() {
        IntentFilter filter =
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED);

        Intent battery = registerReceiver(null, filter);

        if (battery != null && batteryText != null) {

            int level = battery.getIntExtra(
                    BatteryManager.EXTRA_LEVEL, -1);

            int scale = battery.getIntExtra(
                    BatteryManager.EXTRA_SCALE, -1);

            if (level >= 0 && scale > 0) {
                batteryText.setText(
                        "BATTERY: " + (level * 100 / scale) + "%");
            }
        }
    }

    void openGestureControl() {
        try {
            Intent intent = new Intent(
                    MainActivity.this, GestureActivity.class);

            startActivity(intent);

        } catch (Exception e) {
            showError("GESTURE LAUNCH ERROR", e);
        }
    }

    void showError(String title, Exception error) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(error.toString())
                .setPositiveButton("OK", null)
                .show();
    }

    void showApps() {
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        java.util.List<android.content.pm.ResolveInfo> apps =
                getPackageManager().queryIntentActivities(intent, 0);

        String[] names = new String[apps.size()];

        for (int i = 0; i < apps.size(); i++) {
            names[i] = apps.get(i).loadLabel(
                    getPackageManager()).toString();
        }

        new AlertDialog.Builder(this)
                .setTitle("APPLICATIONS")
                .setItems(names, (dialog, which) -> {

                    String packageName =
                            apps.get(which).activityInfo.packageName;

                    Intent launch =
                            getPackageManager().getLaunchIntentForPackage(
                                    packageName);

                    if (launch != null) {
                        startActivity(launch);
                    }
                })
                .setNegativeButton("CLOSE", null)
                .show();
    }

    void openSettings() {
        new AlertDialog.Builder(this)
            .setTitle("FINDROID SETTINGS")
            .setItems(new String[] {
                "CHECK FOR UPDATES",
                "ANDROID SETTINGS",
                "CLOSE"
            }, (dialog, which) -> {
                if (which == 0) {
                    UpdateManager.check(this);
                } else if (which == 1) {
                    startActivity(new Intent(
                        android.provider.Settings.ACTION_SETTINGS));
                }
            })
            .show();
    }

    void showNotificationInfo() {
        new AlertDialog.Builder(this)
                .setTitle("NOTIFICATION CENTRE")
                .setMessage(
                        "Notification integration will be added " +
                        "in a future development stage.")
                .setPositiveButton("OK", null)
                .show();
    }

    // FINDROID X23 VOICE ASSISTANT

    void showVoiceInfo() {
        new AlertDialog.Builder(this)
                .setTitle("FINDROID X23 VOICE CORE")
                .setMessage(
                        "OFFLINE VOICE ASSISTANT\n\n" +
                        "Wake phrase: Hey Jarvis\n" +
                        "Speech recognition: Offline\n" +
                        "Voice response: Enabled\n\n" +
                        "Choose an action."
                )
                .setPositiveButton("START LISTENING",
                        (dialog, which) -> {

                    if (Build.VERSION.SDK_INT >= 23 &&
                            checkSelfPermission(
                                    Manifest.permission.RECORD_AUDIO)
                                    != PackageManager.PERMISSION_GRANTED) {

                        requestPermissions(
                                new String[]{
                                    Manifest.permission.RECORD_AUDIO
                                },
                                VOICE_PERMISSION_CODE
                        );

                    } else {
                        requestContactsPermissionThenStart();
                    }

                })
                .setNegativeButton("STOP LISTENING",
                        (dialog, which) -> {

                    Intent intent = new Intent(
                            MainActivity.this,
                            VoiceAssistantService.class
                    );

                    intent.setAction(
                            VoiceAssistantService.ACTION_STOP);

                    startService(intent);

                    Toast.makeText(
                            this,
                            "Voice assistant stopped",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .setNeutralButton("CLOSE", null)
                .show();
    }

    void requestContactsPermissionThenStart() {

        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(
                        Manifest.permission.READ_CONTACTS)
                        != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{
                        Manifest.permission.READ_CONTACTS
                    },
                    CONTACT_PERMISSION_CODE
            );

        } else {
            startVoiceAssistant();
        }
    }

    void startVoiceAssistant() {
        try {
            Intent intent = new Intent(
                    this,
                    VoiceAssistantService.class
            );

            intent.setAction(
                    VoiceAssistantService.ACTION_START);

            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }

            Toast.makeText(
                    this,
                    "FINDROID voice engine starting",
                    Toast.LENGTH_LONG
            ).show();

        } catch (Exception e) {
            showError("VOICE ENGINE ERROR", e);
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults);

        if (requestCode == VOICE_PERMISSION_CODE) {

            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                requestContactsPermissionThenStart();

            } else {
                Toast.makeText(
                        this,
                        "Microphone permission is required",
                        Toast.LENGTH_LONG
                ).show();
            }

        } else if (requestCode == CONTACT_PERMISSION_CODE) {

            if (grantResults.length == 0 ||
                    grantResults[0] != PackageManager.PERMISSION_GRANTED) {

                Toast.makeText(
                        this,
                        "Contacts permission denied. Contact calling will be unavailable.",
                        Toast.LENGTH_LONG
                ).show();
            }

            startVoiceAssistant();
        }
    }

    // CLEAN DEEP SPACE BACKGROUND

    public class HolographicBackground extends View {

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator animator;

        float movement;

        float[] sx = new float[75];
        float[] sy = new float[75];

        public HolographicBackground(Context c) {
            super(c);

            for (int i = 0; i < sx.length; i++) {
                sx[i] = (float) Math.random();
                sy[i] = (float) Math.random();
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();

            animator = ValueAnimator.ofFloat(0, 360);
            animator.setDuration(24000);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());

            animator.addUpdateListener(a -> {
                movement = (float) a.getAnimatedValue();
                invalidate();
            });

            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }

            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);

            float w = getWidth();
            float h = getHeight();
            float d = getResources()
                    .getDisplayMetrics().density;

            p.setShader(new LinearGradient(
                    0, 0, w, h,
                    new int[]{
                            Color.rgb(1, 4, 13),
                            Color.rgb(3, 12, 30),
                            Color.rgb(1, 5, 16)
                    },
                    null, Shader.TileMode.CLAMP));

            p.setStyle(Paint.Style.FILL);
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            float radius = Math.min(w, h) * 0.65f;

            p.setShader(new RadialGradient(
                    w / 2f, h / 2f, radius,
                    new int[]{
                            Color.argb(35, 0, 145, 255),
                            Color.argb(13, 0, 90, 200),
                            Color.TRANSPARENT
                    },
                    null, Shader.TileMode.CLAMP));

            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            for (int i = 0; i < sx.length; i++) {

                float x = sx[i] * w;
                float y = sy[i] * h;

                float twinkle = (float) (
                        0.5 + 0.5 * Math.sin(
                                Math.toRadians(movement * 3 + i * 31)));

                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.argb(
                        (int) (45 + twinkle * 130),
                        100, 210, 255));

                c.drawCircle(x, y,
                        (1 + (i % 3)) * d, p);
            }

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(Color.argb(65, 0, 190, 255));

            float margin = dp(13);

            c.drawRect(margin, margin,
                    w - margin, h - margin, p);
        }
    }

    // PREMIUM JARVIS ENERGY REACTOR

    public class HolographicCoreView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float rotation;
        float pulse;

        ValueAnimator animator;

        public HolographicCoreView(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();

            animator = ValueAnimator.ofFloat(0, 360);
            animator.setDuration(8500);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());

            animator.addUpdateListener(a -> {
                rotation = (float) a.getAnimatedValue();

                pulse = (float) Math.sin(
                        Math.toRadians(rotation * 2));

                invalidate();
            });

            animator.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }

            super.onDetachedFromWindow();
        }

        void drawRing(Canvas c, float cx, float cy,
                      float radius, float angle,
                      float scaleY, int alpha, float width) {

            c.save();
            c.rotate(angle, cx, cy);
            c.scale(1, scaleY, cx, cy);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(width));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Color.argb(alpha, 0, 205, 255));
            paint.setShadowLayer(dp(9), 0, 0,
                    Color.rgb(0, 135, 255));

            RectF oval = new RectF(
                    cx - radius, cy - radius,
                    cx + radius, cy + radius);

            c.drawArc(oval, 5, 105, false, paint);
            c.drawArc(oval, 145, 85, false, paint);
            c.drawArc(oval, 265, 65, false, paint);

            paint.clearShadowLayer();
            c.restore();
        }

        void drawEnergy(Canvas c, float x, float y,
                        float radius, int color) {

            paint.setStyle(Paint.Style.FILL);

            paint.setShader(new RadialGradient(
                    x, y, radius,
                    new int[]{
                            color,
                            Color.argb(65, 0, 145, 255),
                            Color.TRANSPARENT
                    },
                    null, Shader.TileMode.CLAMP));

            c.drawCircle(x, y, radius, paint);
            paint.setShader(null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            float d = getResources()
                    .getDisplayMetrics().density;

            float r = Math.min(
                    getWidth(), getHeight()) * 0.205f;

            drawEnergy(canvas, cx, cy, r * 3.4f,
                    Color.argb(115, 0, 150, 255));

            drawRing(canvas, cx, cy, r * 2.5f,
                    rotation, 0.45f, 155, 2.2f);

            drawRing(canvas, cx, cy, r * 2.15f,
                    -rotation * 0.8f, 0.72f, 185, 2.5f);

            drawRing(canvas, cx, cy, r * 1.75f,
                    rotation * 1.3f, 0.55f, 220, 3f);

            canvas.save();
            canvas.rotate(rotation, cx, cy);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f * d);
            paint.setColor(Color.argb(190, 100, 225, 255));

            canvas.drawCircle(cx, cy, r * 1.45f, paint);

            for (int i = 0; i < 12; i++) {

                canvas.save();
                canvas.rotate(i * 30, cx, cy);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.rgb(0, 170, 235));

                RectF plate = new RectF(
                        cx - dp(3), cy - r * 1.45f,
                        cx + dp(3), cy - r * 1.22f);

                canvas.drawRoundRect(
                        plate, dp(3), dp(3), paint);

                canvas.restore();
            }

            canvas.restore();

            canvas.save();
            canvas.rotate(-rotation * 1.8f, cx, cy);

            for (int i = 0; i < 10; i++) {

                canvas.save();
                canvas.rotate(i * 36, cx, cy);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(180, 0, 195, 255));
                paint.setShadowLayer(dp(6), 0, 0,
                        Color.BLUE);

                RectF blade = new RectF(
                        cx - dp(5), cy - r * 1.05f,
                        cx + dp(5), cy - r * 0.45f);

                canvas.drawRoundRect(
                        blade, dp(5), dp(5), paint);

                paint.clearShadowLayer();
                canvas.restore();
            }

            canvas.restore();

            for (int i = 0; i < 24; i++) {

                double angle = Math.toRadians(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        + i * 15);

                float orbit = r * (1.25f + (i % 4) * 0.22f);

                float x = cx + (float) Math.cos(angle) * orbit;

                float y = cy + (float) Math.sin(angle)
                        * orbit * 0.65f;

                drawEnergy(canvas, x, y, dp(9),
                        Color.argb(180, 0, 200, 255));

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);

                canvas.drawCircle(x, y, dp(2), paint);
            }

            drawEnergy(canvas, cx, cy, r * 1.25f,
                    Color.argb(210, 0, 190, 255));

            paint.setStyle(Paint.Style.FILL);

            paint.setShader(new RadialGradient(
                    cx - r * 0.24f,
                    cy - r * 0.25f,
                    r * (0.85f + pulse * 0.025f),
                    new int[]{
                            Color.WHITE,
                            Color.rgb(95, 225, 255),
                            Color.rgb(0, 120, 225),
                            Color.rgb(2, 17, 48)
                    },
                    null, Shader.TileMode.CLAMP));

            canvas.drawCircle(cx, cy,
                    r * (0.76f + pulse * 0.018f), paint);

            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(100, 235, 255));
            paint.setShadowLayer(dp(12), 0, 0,
                    Color.rgb(0, 160, 255));

            canvas.drawCircle(cx, cy, r * 0.76f, paint);

            paint.clearShadowLayer();

            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create(
                    "sans-serif-light", Typeface.BOLD));
            paint.setTextSize(29 * d);
            paint.setColor(Color.WHITE);

            canvas.drawText(
                    "X23", cx, cy + 10 * d, paint);
        }
    }
}
