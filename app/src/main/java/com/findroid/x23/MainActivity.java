
package com.findroid.x23;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.ActivityInfo;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installCrashRecorder();

        setRequestedOrientation(
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);

        getWindow().setStatusBarColor(Color.rgb(2, 8, 22));
        getWindow().setNavigationBarColor(Color.rgb(2, 8, 22));

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(Color.rgb(2, 8, 22));

        screen.addView(new HolographicBackground(this),
                new FrameLayout.LayoutParams(-1, -1));

        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(10), dp(5), dp(10), dp(5));

        screen.addView(main,
                new FrameLayout.LayoutParams(-1, -1));

        // TOP COMMAND BAR
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setOrientation(LinearLayout.HORIZONTAL);

        TextView brand = text(
                "FINDROID X23", 21, Color.WHITE, true);

        top.addView(brand,
                new LinearLayout.LayoutParams(0, -2, 1));

        TextView system = text(
                "● SYSTEM ONLINE  |  JARVIS INTERFACE",
                11, Color.rgb(0, 240, 170), true);

        system.setGravity(Gravity.CENTER);
        top.addView(system);

        main.addView(top,
                new LinearLayout.LayoutParams(-1, dp(42)));

        View line = new View(this);
        line.setBackgroundColor(
                Color.argb(150, 0, 190, 255));

        main.addView(line,
                new LinearLayout.LayoutParams(-1, dp(1)));

        // MAIN THREE-ZONE DASHBOARD
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(0, dp(5), 0, dp(5));

        main.addView(content,
                new LinearLayout.LayoutParams(-1, 0, 1));

        // LEFT PANEL
        LinearLayout left = panelColumn();

        content.addView(left,
                new LinearLayout.LayoutParams(0, -1, 1.05f));

        addHeading(left, "SYSTEM CONTROLS");

        addControl(left, "APPLICATIONS",
                "Open installed apps", () -> showApps());

        addControl(left, "DEVICE SETTINGS",
                "Android controls", () -> openSettings());

        addControl(left, "BATTERY STATUS",
                "Power information", () -> updateBattery());

        // CENTRAL REACTOR
        LinearLayout centre = new LinearLayout(this);
        centre.setGravity(Gravity.CENTER);
        centre.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams centreParams =
                new LinearLayout.LayoutParams(0, -1, 1.9f);

        centreParams.setMargins(dp(5), 0, dp(5), 0);
        content.addView(centre, centreParams);

        TextView coreLabel = text(
                "X23 HOLOGRAPHIC REACTOR",
                12, blue, true);

        coreLabel.setGravity(Gravity.CENTER);
        centre.addView(coreLabel);

        HolographicCoreView core =
                new HolographicCoreView(this);

        centre.addView(core,
                new LinearLayout.LayoutParams(-1, 0, 1));

        TextView wake = text(
                "WAKE PHRASE: HEY JARVIS",
                10, Color.WHITE, true);

        wake.setGravity(Gravity.CENTER);
        centre.addView(wake);

        TextView voice = text(
                "VOICE ENGINE: STANDBY",
                9, Color.LTGRAY, false);

        voice.setGravity(Gravity.CENTER);
        centre.addView(voice);

        // RIGHT PANEL
        LinearLayout right = panelColumn();

        content.addView(right,
                new LinearLayout.LayoutParams(0, -1, 1.05f));

        addHeading(right, "ASSISTANT MODULES");

        addControl(right, "GESTURE CONTROL",
                "Air-hand interaction",
                () -> openGestureControl());

        addControl(right, "VOICE ASSISTANT",
                "Hey Jarvis information",
                () -> showVoiceInfo());

        addControl(right, "NOTIFICATIONS",
                "Notification integration",
                () -> showNotificationInfo());

        // BOTTOM SYSTEM BAR
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setOrientation(LinearLayout.HORIZONTAL);

        batteryText = text(
                "BATTERY: CHECKING", 10, Color.WHITE, true);

        bottom.addView(batteryText,
                new LinearLayout.LayoutParams(0, -2, 1));

        updateBattery();

        TextView device = text(
                "ANDROID " + Build.VERSION.RELEASE +
                "  |  " + Build.MODEL,
                9, blue, true);

        device.setGravity(Gravity.RIGHT);
        bottom.addView(device);

        main.addView(bottom,
                new LinearLayout.LayoutParams(-1, dp(25)));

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

    LinearLayout panelColumn() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER);
        p.setPadding(dp(5), dp(5), dp(5), dp(5));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(205, 4, 17, 39));
        bg.setCornerRadius(dp(13));
        bg.setStroke(dp(1),
                Color.argb(190, 0, 190, 255));

        p.setBackground(bg);
        return p;
    }

    void addHeading(LinearLayout parent, String title) {
        TextView h = text(title, 10, blue, true);
        h.setGravity(Gravity.CENTER);
        h.setPadding(0, dp(5), 0, dp(8));
        parent.addView(h);
    }

    void addControl(LinearLayout parent,
                    String title, String description,
                    Runnable action) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(9), dp(6), dp(5), dp(6));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(220, 8, 31, 59));
        bg.setCornerRadius(dp(9));
        bg.setStroke(dp(1),
                Color.argb(180, 0, 180, 245));

        card.setBackground(bg);

        TextView name = text(
                title, 10, Color.WHITE, true);

        TextView desc = text(
                description, 8, Color.LTGRAY, false);

        card.addView(name);
        card.addView(desc);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, 0, 1);

        params.setMargins(0, dp(3), 0, dp(3));
        parent.addView(card, params);

        card.setOnClickListener(v -> action.run());
    }

    GradientDrawable panel() {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(12, 27, 52));
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), blue);
        return bg;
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
        startActivity(new Intent(
                android.provider.Settings.ACTION_SETTINGS));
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

    // PREMIUM HOLOGRAPHIC BACKGROUND

    public class HolographicBackground extends View {

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ValueAnimator animator;

        float movement = 0;
        float[] particleX = new float[32];
        float[] particleY = new float[32];

        public HolographicBackground(Context c) {
            super(c);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);

            for (int i = 0; i < 32; i++) {
                particleX[i] = (float) Math.random();
                particleY[i] = (float) Math.random();
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();

            animator = ValueAnimator.ofFloat(0, 360);
            animator.setDuration(14000);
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

        void drawLine(Canvas c, float x1, float y1,
                      float x2, float y2,
                      int color, float width) {

            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(width);
            p.setColor(color);
            p.clearShadowLayer();

            c.drawLine(x1, y1, x2, y2, p);
        }

        void glowingLine(Canvas c, float x1, float y1,
                         float x2, float y2,
                         float width, int alpha) {

            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(width);
            p.setColor(Color.argb(alpha, 0, 210, 255));
            p.setShadowLayer(dp(9), 0, 0,
                    Color.rgb(0, 150, 255));

            c.drawLine(x1, y1, x2, y2, p);
            p.clearShadowLayer();
        }

        void joint(Canvas c, float x, float y, float radius) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(0, 225, 255));
            p.setShadowLayer(dp(12), 0, 0,
                    Color.rgb(0, 130, 255));

            c.drawCircle(x, y, radius, p);
            p.clearShadowLayer();

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1));
            p.setColor(Color.argb(180, 170, 245, 255));
            c.drawCircle(x, y, radius * 1.8f, p);
        }

        void drawHuman(Canvas c, float x, float y, float s) {

            c.save();

            c.translate(x, y);
            c.scale(s, s);

            int alpha = 125 + (int) (
                    25 * Math.sin(Math.toRadians(movement * 2)));

            // Outer holographic aura
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(13, 0, 180, 255));
            c.drawOval(-0.85f, -1.45f,
                    0.85f, 1.75f, p);

            // Head
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.035f);
            p.setColor(Color.argb(alpha, 60, 220, 255));
            p.setShadowLayer(dp(12) / s, 0, 0,
                    Color.rgb(0, 160, 255));

            RectF head = new RectF(
                    -0.23f, -1.48f,
                    0.23f, -0.98f);

            c.drawOval(head, p);

            p.clearShadowLayer();

            // Face details
            drawLine(c, -0.13f, -1.28f,
                    -0.06f, -1.28f,
                    Color.argb(180, 100, 235, 255), 0.018f);

            drawLine(c, 0.06f, -1.28f,
                    0.13f, -1.28f,
                    Color.argb(180, 100, 235, 255), 0.018f);

            drawLine(c, -0.07f, -1.12f,
                    0.07f, -1.12f,
                    Color.argb(130, 100, 235, 255), 0.014f);

            // Neck
            glowingLine(c, -0.09f, -0.99f,
                    -0.09f, -0.83f, 0.025f, alpha);

            glowingLine(c, 0.09f, -0.99f,
                    0.09f, -0.83f, 0.025f, alpha);

            // Shoulders and chest
            glowingLine(c, -0.09f, -0.83f,
                    -0.43f, -0.72f, 0.035f, alpha);

            glowingLine(c, 0.09f, -0.83f,
                    0.43f, -0.72f, 0.035f, alpha);

            glowingLine(c, -0.43f, -0.72f,
                    -0.34f, -0.25f, 0.035f, alpha);

            glowingLine(c, 0.43f, -0.72f,
                    0.34f, -0.25f, 0.035f, alpha);

            glowingLine(c, -0.34f, -0.25f,
                    -0.27f, 0.15f, 0.035f, alpha);

            glowingLine(c, 0.34f, -0.25f,
                    0.27f, 0.15f, 0.035f, alpha);

            glowingLine(c, -0.27f, 0.15f,
                    0.27f, 0.15f, 0.035f, alpha);

            // Body centre
            glowingLine(c, 0, -0.79f,
                    0, 0.12f, 0.022f, alpha);

            // Chest energy circuits
            for (int i = 0; i < 3; i++) {
                float yy = -0.58f + i * 0.19f;

                drawLine(c, -0.20f, yy,
                        0.20f, yy,
                        Color.argb(125, 0, 210, 255),
                        0.012f);
            }

            // Arms
            glowingLine(c, -0.43f, -0.72f,
                    -0.59f, -0.35f, 0.04f, alpha);

            glowingLine(c, -0.59f, -0.35f,
                    -0.72f, 0.12f, 0.035f, alpha);

            glowingLine(c, 0.43f, -0.72f,
                    0.59f, -0.35f, 0.04f, alpha);

            glowingLine(c, 0.59f, -0.35f,
                    0.72f, 0.12f, 0.035f, alpha);

            // Hands
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.025f);
            p.setColor(Color.argb(alpha, 0, 220, 255));

            c.drawCircle(-0.72f, 0.17f, 0.10f, p);
            c.drawCircle(0.72f, 0.17f, 0.10f, p);

            // Waist
            glowingLine(c, -0.27f, 0.15f,
                    -0.22f, 0.38f, 0.035f, alpha);

            glowingLine(c, 0.27f, 0.15f,
                    0.22f, 0.38f, 0.035f, alpha);

            glowingLine(c, -0.22f, 0.38f,
                    0.22f, 0.38f, 0.035f, alpha);

            // Legs
            glowingLine(c, -0.22f, 0.38f,
                    -0.31f, 0.88f, 0.045f, alpha);

            glowingLine(c, -0.31f, 0.88f,
                    -0.38f, 1.45f, 0.04f, alpha);

            glowingLine(c, 0.22f, 0.38f,
                    0.31f, 0.88f, 0.045f, alpha);

            glowingLine(c, 0.31f, 0.88f,
                    0.38f, 1.45f, 0.04f, alpha);

            // Foot outlines
            glowingLine(c, -0.38f, 1.45f,
                    -0.56f, 1.53f, 0.035f, alpha);

            glowingLine(c, 0.38f, 1.45f,
                    0.56f, 1.53f, 0.035f, alpha);

            // Glowing joints
            joint(c, -0.43f, -0.72f, 0.045f);
            joint(c, 0.43f, -0.72f, 0.045f);
            joint(c, -0.59f, -0.35f, 0.045f);
            joint(c, 0.59f, -0.35f, 0.045f);
            joint(c, -0.72f, 0.12f, 0.045f);
            joint(c, 0.72f, 0.12f, 0.045f);
            joint(c, -0.22f, 0.38f, 0.045f);
            joint(c, 0.22f, 0.38f, 0.045f);
            joint(c, -0.31f, 0.88f, 0.045f);
            joint(c, 0.31f, 0.88f, 0.045f);

            // Scanning rings around body
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.012f);
            p.setColor(Color.argb(90, 0, 200, 255));

            c.drawOval(-0.60f, -1.58f,
                    0.60f, 1.62f, p);

            c.drawOval(-0.76f, -1.58f,
                    0.76f, 1.62f, p);

            c.restore();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);

            float w = getWidth();
            float h = getHeight();
            float d = getResources()
                    .getDisplayMetrics().density;

            // Dark blue atmospheric background
            p.setShader(new LinearGradient(
                    0, 0, w, h,
                    new int[] {
                            Color.rgb(2, 8, 22),
                            Color.rgb(4, 18, 43),
                            Color.rgb(2, 8, 22)
                    },
                    null, Shader.TileMode.CLAMP));

            p.setStyle(Paint.Style.FILL);
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            // Digital grid
            for (int x = 0; x < w; x += dp(28)) {
                drawLine(c, x, 0, x, h,
                        Color.argb(27, 0, 185, 255), d);
            }

            for (int y = 0; y < h; y += dp(28)) {
                drawLine(c, 0, y, w, y,
                        Color.argb(27, 0, 185, 255), d);
            }

            // Moving scan beam
            float scan = (movement / 360f) * h;

            p.setShader(new LinearGradient(
                    0, scan - dp(30),
                    0, scan + dp(30),
                    new int[] {
                            Color.TRANSPARENT,
                            Color.argb(45, 0, 200, 255),
                            Color.TRANSPARENT
                    },
                    null, Shader.TileMode.CLAMP));

            c.drawRect(0, scan - dp(30),
                    w, scan + dp(30), p);

            p.setShader(null);

            drawLine(c, 0, scan, w, scan,
                    Color.argb(100, 0, 220, 255), 2 * d);

            // Floating holographic particles
            for (int i = 0; i < particleX.length; i++) {

                float x = particleX[i] * w;

                float y = (particleY[i] * h
                        + movement * (0.35f + (i % 4) * 0.1f))
                        % h;

                float radius = (1.2f + (i % 3)) * d;

                p.setShader(null);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.argb(
                        130, 0, 210, 255));

                p.setShadowLayer(dp(7), 0, 0,
                        Color.rgb(0, 140, 255));

                c.drawCircle(x, y, radius, p);
                p.clearShadowLayer();
            }

            // Central holographic human
            float humanX = w * 0.50f;
            float humanY = h * 0.49f;
            float humanScale = Math.min(w, h) * 0.245f;

            drawHuman(c, humanX, humanY, humanScale);

            // Holographic floor projection
            float floorY = h * 0.91f;

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(d);
            p.setColor(Color.argb(100, 0, 190, 255));
            p.setShadowLayer(dp(10), 0, 0,
                    Color.rgb(0, 120, 255));

            for (int i = 0; i < 4; i++) {
                RectF floor = new RectF(
                        humanX - dp(35 + i * 13),
                        floorY - dp(7 + i * 2),
                        humanX + dp(35 + i * 13),
                        floorY + dp(7 + i * 2));

                c.drawOval(floor, p);
            }

            p.clearShadowLayer();

            // Corner interface markers
            float corner = dp(20);
            float length = dp(22);

            int markerColor =
                    Color.argb(170, 0, 210, 255);

            drawLine(c, corner, corner,
                    corner + length, corner,
                    markerColor, 2 * d);

            drawLine(c, corner, corner,
                    corner, corner + length,
                    markerColor, 2 * d);

            drawLine(c, w - corner, corner,
                    w - corner - length, corner,
                    markerColor, 2 * d);

            drawLine(c, w - corner, corner,
                    w - corner, corner + length,
                    markerColor, 2 * d);

            drawLine(c, corner, h - corner,
                    corner + length, h - corner,
                    markerColor, 2 * d);

            drawLine(c, corner, h - corner,
                    corner, h - corner - length,
                    markerColor, 2 * d);

            drawLine(c, w - corner, h - corner,
                    w - corner - length, h - corner,
                    markerColor, 2 * d);

            drawLine(c, w - corner, h - corner,
                    w - corner, h - corner - length,
                    markerColor, 2 * d);
        }
    }

    // CENTRAL ANIMATED X23 REACTOR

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
            animator.setDuration(6500);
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

        void glow(Canvas c, float x, float y,
                  float r, int color) {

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

            float r = Math.min(
                    getWidth(), getHeight()) * 0.24f;

            // Outer energy field
            glow(canvas, cx, cy, r * 3f,
                    Color.argb(90, 0, 150, 255));

            // Three rotating reactor rings
            for (int i = 0; i < 3; i++) {

                canvas.save();

                canvas.rotate(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        * (0.7f + i * 0.25f),
                        cx, cy);

                canvas.scale(1f, 0.55f, cx, cy);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(
                        (2.5f - i * 0.4f) * d);

                paint.setColor(
                        Color.argb(190, 0, 210, 255));

                paint.setShadowLayer(
                        dp(7), 0, 0,
                        Color.rgb(0, 140, 255));

                RectF oval = new RectF(
                        cx - r * (1.4f + i * 0.22f),
                        cy - r * (1.4f + i * 0.22f),
                        cx + r * (1.4f + i * 0.22f),
                        cy + r * (1.4f + i * 0.22f));

                canvas.drawArc(oval, 0, 105, false, paint);
                canvas.drawArc(oval, 145, 75, false, paint);
                canvas.drawArc(oval, 260, 65, false, paint);

                paint.clearShadowLayer();
                canvas.restore();
            }

            // Inner turbine
            canvas.save();
            canvas.rotate(-rotation * 1.8f, cx, cy);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(0, 220, 255));

            RectF turbine = new RectF(
                    cx - r, cy - r,
                    cx + r, cy + r);

            for (int i = 0; i < 8; i++) {
                canvas.drawArc(
                        turbine, i * 45, 24, false, paint);
            }

            canvas.restore();

            // Orbiting energy particles
            for (int i = 0; i < 18; i++) {

                double a = Math.toRadians(
                        rotation * (i % 2 == 0 ? 1 : -1)
                        + i * 20);

                float orbit = r * (1.1f + (i % 3) * 0.2f);

                float x = cx + (float) Math.cos(a) * orbit;

                float y = cy + (float) Math.sin(a)
                        * orbit * 0.6f;

                glow(canvas, x, y, 8 * d,
                        Color.argb(190, 0, 210, 255));

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.WHITE);

                canvas.drawCircle(x, y, 2 * d, paint);
            }

            // Energy sphere
            glow(canvas, cx, cy, r * 1.1f,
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

            // Sphere outline
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * d);
            paint.setColor(Color.rgb(80, 235, 255));

            canvas.drawCircle(cx, cy, r * 0.78f, paint);

            // X23 identity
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
