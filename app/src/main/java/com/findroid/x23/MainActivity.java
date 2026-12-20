
package com.findroid.x23;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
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
        root.setPadding(22, 28, 22, 30);
        root.setBackgroundColor(Color.rgb(5, 12, 30));

        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("FINDROID", 30, Color.WHITE, true);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand);

        TextView subtitle = text(
                "X23  |  ANDROID CONTROL SYSTEM",
                11, blue, true);
        subtitle.setGravity(Gravity.CENTER);

        addSpace(8);
        root.addView(subtitle);

        addSpace(28);

        TextView status = text(
                "SYSTEM ONLINE", 13, Color.GREEN, true);
        status.setGravity(Gravity.CENTER);
        root.addView(status);

        addSpace(18);

        LinearLayout core = new LinearLayout(this);
        core.setGravity(Gravity.CENTER);
        core.setOrientation(LinearLayout.VERTICAL);
        core.setPadding(20, 30, 20, 30);
        core.setBackground(panel());

        TextView symbol = text("◉", 76, blue, true);
        symbol.setGravity(Gravity.CENTER);
        core.addView(symbol);

        TextView assistant = text(
                "NEXUS CORE", 21, Color.WHITE, true);
        assistant.setGravity(Gravity.CENTER);
        core.addView(assistant);

        TextView wake = text(
                "VOICE SYSTEM STANDBY",
                11, Color.LTGRAY, false);
        wake.setGravity(Gravity.CENTER);
        core.addView(wake);

        root.addView(core);

        addSpace(24);

        batteryText = text(
                "BATTERY: CHECKING...",
                14, Color.WHITE, true);
        root.addView(batteryText);
        updateBattery();

        addSpace(20);
        heading("CONTROL CENTRE");

        addButton("APPLICATION LAUNCHER",
                "Open installed applications",
                () -> showApps());

        addButton("DEVICE SETTINGS",
                "Manage your Android device",
                () -> openSettings());

        addButton("NOTIFICATION CENTRE",
                "View your phone notifications",
                () -> showNotificationInfo());

        addButton("VOICE ASSISTANT",
                "Prepare the NEXUS voice interface",
                () -> showVoiceInfo());

        addButton("GESTURE CONTROL",
                "Control FINDROID using air-hand movements",
                () -> openGestureControl());

        addSpace(22);
        heading("SYSTEM INFORMATION");

        TextView info = text(
                "DEVICE: " + Build.MODEL +
                "\nANDROID: " + Build.VERSION.RELEASE +
                "\nAPP VERSION: 1.0" +
                "\nENGINE: FINDROID X23",
                13, Color.LTGRAY, false);

        info.setPadding(16, 18, 16, 18);
        info.setBackground(panel());
        root.addView(info);

        addSpace(25);

        TextView footer = text(
                "FINDROID X23  •  YOUR PERSONAL ANDROID ASSISTANT",
                10, blue, true);
        footer.setGravity(Gravity.CENTER);
        root.addView(footer);
    }

    void installCrashRecorder() {

        Thread.setDefaultUncaughtExceptionHandler(
                (thread, error) -> {

            try {
                File file = new File(
                        getFilesDir(), "findroid_crash.txt");

                PrintWriter writer = new PrintWriter(
                        new FileWriter(file));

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

    GradientDrawable panel() {

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(12, 27, 52));
        bg.setCornerRadius(24);
        bg.setStroke(1, Color.rgb(0, 115, 175));

        return bg;
    }

    void addSpace(int height) {

        View space = new View(this);

        root.addView(space,
                new LinearLayout.LayoutParams(1, height));
    }

    void heading(String value) {

        TextView h = text(value, 15, blue, true);
        h.setPadding(0, 0, 0, 12);

        root.addView(h);
    }

    void addButton(String title,
                   String description,
                   Runnable action) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 16, 18, 16);
        card.setBackground(panel());

        TextView name = text(
                title, 15, Color.WHITE, true);

        TextView detail = text(
                description, 11, Color.LTGRAY, false);

        card.addView(name);
        card.addView(detail);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);

        params.bottomMargin = 12;

        root.addView(card, params);

        card.setOnClickListener(v -> action.run());
    }

    void updateBattery() {

        IntentFilter filter = new IntentFilter(
                Intent.ACTION_BATTERY_CHANGED);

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
                        "Notification access will be configured " +
                        "in the next development stage.")
                .setPositiveButton("OK", null)
                .show();
    }

    void showVoiceInfo() {

        new AlertDialog.Builder(this)
                .setTitle("NEXUS VOICE")
                .setMessage(
                        "Wake phrase: Hey NEXUS\n\n" +
                        "Voice activation will be added " +
                        "in a later development stage.")
                .setPositiveButton("OK", null)
                .show();
    }
}
