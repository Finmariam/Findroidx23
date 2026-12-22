package com.findroid.x23;

import android.app.*;
import android.os.*;
import android.content.*;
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

    LinearLayout root;
    TextView batteryText;

    int blue = Color.rgb(0, 190, 255);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        installCrashRecorder();

        getWindow().setStatusBarColor(Color.rgb(5, 12, 30));
        getWindow().setNavigationBarColor(Color.rgb(5, 12, 30));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(25), dp(20), dp(30));
        root.setBackgroundColor(Color.rgb(5, 12, 30));

        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("FINDROID X23", 29, Color.WHITE, true);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand);

        TextView subtitle = text(
                "PERSONAL ANDROID CONTROL SYSTEM",
                11, blue, true);
        subtitle.setGravity(Gravity.CENTER);

        addSpace(8);
        root.addView(subtitle);

        addSpace(22);

        TextView status = text(
                "● SYSTEM ONLINE",
                13, Color.rgb(0, 230, 150), true);
        status.setGravity(Gravity.CENTER);
        root.addView(status);

        addSpace(12);

        HolographicCoreView hologram = new HolographicCoreView(this);

        root.addView(hologram,
                new LinearLayout.LayoutParams(
                        -1, dp(255)));

        TextView coreTitle = text(
                "FINDROID X23 CORE",
                19, Color.WHITE, true);
        coreTitle.setGravity(Gravity.CENTER);
        root.addView(coreTitle);

        TextView wake = text(
                "WAKE PHRASE: HEY JARVIS",
                11, blue, true);
        wake.setGravity(Gravity.CENTER);
        root.addView(wake);

        TextView voiceStatus = text(
                "VOICE ENGINE: NOT YET ACTIVATED",
                10, Color.LTGRAY, false);
        voiceStatus.setGravity(Gravity.CENTER);
        root.addView(voiceStatus);

        addSpace(25);

        batteryText = text(
                "BATTERY: CHECKING...",
                14, Color.WHITE, true);
        batteryText.setGravity(Gravity.CENTER);
        root.addView(batteryText);

        updateBattery();

        addSpace(25);
        heading("CONTROL CENTRE");

        addButton(
                "APPLICATION LAUNCHER",
                "Open installed applications",
                () -> showApps());

        addButton(
                "DEVICE SETTINGS",
                "Manage your Android device",
                () -> openSettings());

        addButton(
                "NOTIFICATION CENTRE",
                "Notification integration is planned",
                () -> showNotificationInfo());

        addButton(
                "VOICE ASSISTANT",
                "Hey Jarvis voice activation is planned",
                () -> showVoiceInfo());

        addButton(
                "GESTURE CONTROL",
                "Control FINDROID using air-hand movements",
                () -> openGestureControl());

        addSpace(22);
        heading("SYSTEM INFORMATION");

        TextView info = text(
                "DEVICE: " + Build.MODEL +
                "\nANDROID: " + Build.VERSION.RELEASE +
                "\nAPP VERSION: 1.1" +
                "\nENGINE: FINDROID X23",
                13, Color.LTGRAY, false);

        info.setPadding(dp(16), dp(18), dp(16), dp(18));
        info.setBackground(panel());
        root.addView(info);

        addSpace(25);

        TextView footer = text(
                "FINDROID X23  •  YOUR PERSONAL ANDROID ASSISTANT",
                10, blue, true);
        footer.setGravity(Gravity.CENTER);
        root.addView(footer);
    }

    int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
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

    void openGestureControl() {
        try {
            Intent intent = new Intent(
                    MainActivity.this,
                    GestureActivity.class);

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

    TextView text(
            String value,
            int size,
            int color,
            boolean bold) {

        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(null,
                bold ? Typeface.BOLD : Typeface.NORMAL);

        return t;
    }

    GradientDrawable panel() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(12, 27, 52));
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), Color.rgb(0, 115, 175));
        return bg;
    }

    void addSpace(int height) {
        View space = new View(this);
        root.addView(space,
                new LinearLayout.LayoutParams(1, dp(height)));
    }

    void heading(String value) {
        TextView h = text(value, 15, blue, true);
        h.setPadding(0, 0, 0, dp(12));
        root.addView(h);
    }

    void addButton(
            String title,
            String description,
            Runnable action) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(panel());

        TextView name = text(
                title, 15, Color.WHITE, true);

        TextView detail = text(
                description, 11, Color.LTGRAY, false);

        card.addView(name);
        card.addView(detail);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);

        params.bottomMargin = dp(12);
        root.addView(card, params);

        card.setOnClickListener(v -> action.run());
    }

    void updateBattery() {
        IntentFilter filter =
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED);

        Intent battery = registerReceiver(null, filter);

        if (battery != null) {
            int level = battery.getIntExtra(
                    BatteryManager.EXTRA_LEVEL, -1);

            int scale = battery.getIntExtra(
                    BatteryManager.EXTRA_SCALE, -1);

            if (level >= 0 && scale > 0) {
                int percent = (level * 100) / scale;

                batteryText.setText(
                        "BATTERY LEVEL: " + percent + "%");
            }
        }
    }

    void showApps() {
        Intent intent = new Intent(
                Intent.ACTION_MAIN, null);

        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        java.util.List<android.content.pm.ResolveInfo> apps =
                getPackageManager().queryIntentActivities(
                        intent, 0);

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
                            getPackageManager()
                            .getLaunchIntentForPackage(packageName);

                    if (launch != null) {
                        startActivity(launch);
                    }
                })
                .setNegativeButton("CLOSE", null)
                .show();
    }

    void openSettings() {
        startActivity(new Intent(
                android.provider.Settings.ACTION_SETTINGS));
    }

    void showNotificationInfo() {
        new AlertDialog.Builder(this)
                .setTitle("NOTIFICATION CENTRE")
                .setMessage(
                        "Notification access will be added " +
                        "in a future development stage.")
                .setPositiveButton("OK", null)
                .show();
    }

    void showVoiceInfo() {
        new AlertDialog.Builder(this)
                .setTitle("HEY JARVIS")
                .setMessage(
                        "Wake phrase: Hey Jarvis\n\n" +
                        "The voice engine is not active yet. " +
                        "It will be integrated in a later stage.")
                .setPositiveButton("OK", null)
                .show();
    }

    // HOLOGRAPHIC CORE ANIMATION

    public class HolographicCoreView extends View {

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float rotation = 0;
        float pulse = 0;
        ValueAnimator animator;

        public HolographicCoreView(Context context) {
            super(context);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();

            animator = ValueAnimator.ofFloat(0, 360);
            animator.setDuration(8000);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());

            animator.addUpdateListener(animation -> {
                rotation = (float) animation.getAnimatedValue();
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

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;

            float scale = getResources()
                    .getDisplayMetrics().density;

            float radius = Math.min(
                    getWidth(), getHeight()) * 0.34f;

            canvas.save();

            // Central holographic glow
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(
                    cx, cy,
                    radius * 1.7f,
                    new int[] {
                            Color.argb(100, 0, 190, 255),
                            Color.argb(35, 0, 110, 220),
                            Color.TRANSPARENT
                    },
                    null,
                    Shader.TileMode.CLAMP));

            canvas.drawCircle(
                    cx, cy, radius * 1.7f, paint);

            paint.setShader(null);

            // Outer rotating rings
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.2f * scale);
            paint.setColor(Color.argb(150, 0, 190, 255));

            canvas.save();
            canvas.rotate(rotation, cx, cy);
            canvas.drawCircle(
                    cx, cy, radius * 1.18f, paint);

            paint.setStrokeWidth(3 * scale);
            canvas.drawArc(
                    cx - radius * 1.18f,
                    cy - radius * 1.18f,
                    cx + radius * 1.18f,
                    cy + radius * 1.18f,
                    20, 95, false, paint);

            canvas.drawArc(
                    cx - radius * 1.18f,
                    cy - radius * 1.18f,
                    cx + radius * 1.18f,
                    cy + radius * 1.18f,
                    200, 65, false, paint);
            canvas.restore();

            // Inner rotating ring
            canvas.save();
            canvas.rotate(-rotation * 1.4f, cx, cy);

            paint.setStrokeWidth(2 * scale);
            paint.setColor(Color.argb(180, 0, 240, 255));

            RectF inner = new RectF(
                    cx - radius * 0.88f,
                    cy - radius * 0.88f,
                    cx + radius * 0.88f,
                    cy + radius * 0.88f);

            canvas.drawArc(inner, 0, 110, false, paint);
            canvas.drawArc(inner, 180, 110, false, paint);

            canvas.restore();

            // Orbiting particles
            paint.setStyle(Paint.Style.FILL);

            for (int i = 0; i < 8; i++) {
                double angle = Math.toRadians(
                        rotation + (i * 45));

                float orbit = radius * 1.18f;

                float x = cx +
                        (float) Math.cos(angle) * orbit;

                float y = cy +
                        (float) Math.sin(angle) * orbit;

                paint.setColor(
                        Color.argb(220, 70, 230, 255));

                canvas.drawCircle(
                        x, y, (3 + pulse) * scale, paint);
            }

            // Central core
            paint.setStyle(Paint.Style.FILL);

            paint.setShader(new RadialGradient(
                    cx, cy,
                    radius * 0.72f,
                    new int[] {
                            Color.rgb(20, 90, 140),
                            Color.rgb(8, 35, 75),
                            Color.rgb(5, 15, 35)
                    },
                    null,
                    Shader.TileMode.CLAMP));

            canvas.drawCircle(
                    cx, cy,
                    radius * (0.72f + pulse * 0.015f),
                    paint);

            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * scale);
            paint.setColor(Color.rgb(0, 200, 255));

            canvas.drawCircle(
                    cx, cy, radius * 0.72f, paint);

            // X23 text
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create(
                    "sans-serif-light", Typeface.BOLD));
            paint.setTextSize(34 * scale);

            canvas.drawText("X23", cx, cy + 11 * scale, paint);

            // Caption
            paint.setTextSize(9 * scale);
            paint.setColor(Color.rgb(0, 210, 255));
            paint.setTypeface(Typeface.DEFAULT_BOLD);

            canvas.drawText(
                    "HOLOGRAPHIC CORE",
                    cx, cy + radius * 1.55f, paint);

            canvas.restore();
        }
    }
}