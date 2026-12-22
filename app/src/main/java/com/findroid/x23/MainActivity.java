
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
                "PERSONAL ANDROID CONTROL SYSTEM", 11, blue, true);
        subtitle.setGravity(Gravity.CENTER);

        addSpace(8);
        root.addView(subtitle);
        addSpace(22);

        TextView status = text(
                "● SYSTEM ONLINE", 13,
                Color.rgb(0, 230, 150), true);
        status.setGravity(Gravity.CENTER);
        root.addView(status);

        addSpace(12);

        HolographicCoreView hologram = new HolographicCoreView(this);
        root.addView(hologram,
                new LinearLayout.LayoutParams(-1, dp(255)));

        TextView coreTitle = text(
                "FINDROID X23 CORE", 19, Color.WHITE, true);
        coreTitle.setGravity(Gravity.CENTER);
        root.addView(coreTitle);

        TextView wake = text(
                "WAKE PHRASE: HEY JARVIS", 11, blue, true);
        wake.setGravity(Gravity.CENTER);
        root.addView(wake);

        TextView voiceStatus = text(
                "VOICE ENGINE: NOT YET ACTIVATED",
                10, Color.LTGRAY, false);
        voiceStatus.setGravity(Gravity.CENTER);
        root.addView(voiceStatus);

        addSpace(25);

        batteryText = text(
                "BATTERY: CHECKING...", 14, Color.WHITE, true);
        batteryText.setGravity(Gravity.CENTER);
        root.addView(batteryText);
        updateBattery();

        addSpace(25);
        heading("CONTROL CENTRE");

        addButton("APPLICATION LAUNCHER",
                "Open installed applications",
                () -> showApps());

        addButton("DEVICE SETTINGS",
                "Manage your Android device",
                () -> openSettings());

        addButton("NOTIFICATION CENTRE",
                "Notification integration is planned",
                () -> showNotificationInfo());

        addButton("VOICE ASSISTANT",
                "Hey Jarvis voice activation is planned",
                () -> showVoiceInfo());

        addButton("GESTURE CONTROL",
                "Control FINDROID using air-hand movements",
                () -> openGestureControl());

        addSpace(22);
        heading("SYSTEM INFORMATION");

        TextView info = text(
                "DEVICE: " + Build.MODEL +
                "\nANDROID: " + Build.VERSION.RELEASE +
                "\nAPP VERSION: 1.2" +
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
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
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

    TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(null, bold ? Typeface.BOLD : Typeface.NORMAL);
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

    void addButton(String title, String description, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(panel());

        card.addView(text(title, 15, Color.WHITE, true));
        card.addView(text(description, 11, Color.LTGRAY, false));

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
                batteryText.setText(
                        "BATTERY LEVEL: " + (level * 100 / scale) + "%");
            }
        }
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
                    if (launch != null) startActivity(launch);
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

    // JARVIS-STYLE HOLOGRAPHIC REACTOR CORE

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
            animator.setDuration(7000);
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

        void glow(Canvas c, float x, float y, float r, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(
                    x, y, r,
                    new int[] {
                            color,
                            Color.argb(35, 0, 150, 255),
                            Color.TRANSPARENT
                    },
                    null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, paint);
            paint.setShader(null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float d = getResources()
                    .getDisplayMetrics().density;
            float r = Math.min(getWidth(), getHeight()) * 0.29f;

            canvas.save();

            // Reactor energy glow
            glow(canvas, cx, cy, r * 2.5f,
                    Color.argb(100, 0, 160, 255));

            // Three rotating outer rings
            for (int i = 0; i < 3; i++) {
                canvas.save();

                canvas.rotate(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        * (0.5f + i * 0.25f), cx, cy);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth((2.5f - i * 0.4f) * d);
                paint.setColor(Color.argb(
                        150 + i * 30, 0, 190, 255));

                RectF oval = new RectF(
                        cx - r * (1.35f + i * 0.19f),
                        cy - r * (1.35f + i * 0.19f),
                        cx + r * (1.35f + i * 0.19f),
                        cy + r * (1.35f + i * 0.19f));

                canvas.scale(1f, 0.55f, cx, cy);

                canvas.drawArc(oval, 0, 100, false, paint);
                canvas.drawArc(oval, 145, 75, false, paint);
                canvas.drawArc(oval, 260, 65, false, paint);

                canvas.restore();
            }

            // Inner rotating turbine
            canvas.save();
            canvas.rotate(-rotation * 1.8f, cx, cy);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(0, 220, 255));

            RectF turbine = new RectF(
                    cx - r * 0.95f, cy - r * 0.95f,
                    cx + r * 0.95f, cy + r * 0.95f);

            for (int i = 0; i < 8; i++) {
                canvas.drawArc(
                        turbine, i * 45, 25, false, paint);
            }
            canvas.restore();

            // Orbiting energy particles
            for (int i = 0; i < 18; i++) {
                double a = Math.toRadians(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        + i * 20);

                float orbit = r * (1.05f + (i % 3) * 0.2f);
                float x = cx + (float) Math.cos(a) * orbit;
                float y = cy + (float) Math.sin(a) * orbit * 0.65f;

                glow(canvas, x, y, 9 * d,
                        Color.argb(180, 0, 210, 255));

                paint.setShader(null);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);
                canvas.drawCircle(x, y, 2.2f * d, paint);
            }

            // Central energy sphere
            glow(canvas, cx, cy, r * 1.05f,
                    Color.argb(180, 0, 180, 255));

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(
                    cx - r * 0.2f,
                    cy - r * 0.2f,
                    r * (0.85f + pulse * 0.025f),
                    new int[] {
                            Color.rgb(100, 235, 255),
                            Color.rgb(0, 115, 205),
                            Color.rgb(4, 30, 75),
                            Color.rgb(2, 10, 30)
                    },
                    null, Shader.TileMode.CLAMP));

            canvas.drawCircle(cx, cy,
                    r * (0.78f + pulse * 0.015f), paint);
            paint.setShader(null);

            // Bright sphere outline
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(80, 235, 255));
            canvas.drawCircle(cx, cy, r * 0.78f, paint);

            // Central energy light
            glow(canvas, cx, cy, r * 0.35f,
                    Color.argb(170, 0, 220, 255));

            // X23 identity
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create(
                    "sans-serif-light", Typeface.BOLD));
            paint.setTextSize(31 * d);
            paint.setColor(Color.WHITE);
            canvas.drawText("X23", cx, cy + 10 * d, paint);

            // Reactor label
            paint.setTextSize(9 * d);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setColor(Color.rgb(0, 220, 255));
            canvas.drawText(
                    "JARVIS REACTOR CORE",
                    cx, cy + r * 1.75f, paint);

            canvas.restore();
        }
    }
}
