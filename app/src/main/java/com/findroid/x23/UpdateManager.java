package com.findroid.x23;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;

import org.json.JSONObject;
import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateManager {

    private static final String API =
        "https://api.github.com/repos/Finmariam/Findroidx23/releases/latest";

    public static void check(Activity activity) {
        AlertDialog progress = new AlertDialog.Builder(activity)
            .setTitle("FINDROID UPDATER")
            .setMessage("Checking for updates...")
            .setCancelable(false)
            .create();

        progress.show();

        new Thread(() -> {
            try {
                HttpURLConnection connection =
                    (HttpURLConnection) new URL(API).openConnection();

                connection.setRequestProperty(
                    "Accept", "application/vnd.github+json");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(20000);

                InputStream input = connection.getInputStream();
                StringBuilder response = new StringBuilder();
                byte[] buffer = new byte[4096];
                int count;

                while ((count = input.read(buffer)) != -1) {
                    response.append(new String(buffer, 0, count, "UTF-8"));
                }

                input.close();
                connection.disconnect();

                JSONObject release = new JSONObject(response.toString());
                String tag = release.optString("tag_name", "");
                JSONArray assets = release.optJSONArray("assets");

                String downloadUrl = null;

                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.getJSONObject(i);
                        String name = asset.optString("name", "");
                        if (name.toLowerCase().endsWith(".apk")) {
                            downloadUrl =
                                asset.optString("browser_download_url", null);
                            break;
                        }
                    }
                }

                if (downloadUrl == null || tag.isEmpty()) {
                    throw new Exception("No APK found in the latest release.");
                }

                String installed = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0)
                    .versionName;

                if (tag.equalsIgnoreCase("v" + installed)
                        || tag.equalsIgnoreCase(installed)) {
                    activity.runOnUiThread(() -> {
                        progress.dismiss();
                        new AlertDialog.Builder(activity)
                            .setTitle("FINDROID X23")
                            .setMessage("You already have the latest version.")
                            .setPositiveButton("OK", null)
                            .show();
                    });
                    return;
                }

                File directory = activity.getExternalFilesDir(null);
                if (directory == null) {
                    throw new Exception("Update storage is unavailable.");
                }

                File apk = new File(directory, "findroid-update.apk");
                File temporary = new File(directory, "findroid-update.apk.part");
                temporary.delete();

                HttpURLConnection download =
                    (HttpURLConnection) new URL(downloadUrl).openConnection();
                download.setConnectTimeout(20000);
                download.setReadTimeout(120000);
                download.setInstanceFollowRedirects(true);

                int downloadCode = download.getResponseCode();
                if (downloadCode != HttpURLConnection.HTTP_OK) {
                    download.disconnect();
                    throw new Exception("APK download failed. HTTP " + downloadCode);
                }

                try (InputStream in = download.getInputStream();
                     OutputStream out = new java.io.FileOutputStream(temporary)) {
                    byte[] data = new byte[8192];
                    int n;
                    while ((n = in.read(data)) != -1) {
                        out.write(data, 0, n);
                    }
                } finally {
                    download.disconnect();
                }

                if (!temporary.exists() || temporary.length() == 0) {
                    temporary.delete();
                    throw new Exception("Downloaded APK is empty.");
                }

                if (apk.exists() && !apk.delete()) {
                    temporary.delete();
                    throw new Exception("Could not replace the old update file.");
                }

                if (!temporary.renameTo(apk)) {
                    temporary.delete();
                    throw new Exception("Could not save the downloaded update.");
                }

                File finalApk = apk;
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    install(activity, finalApk);
                });

            } catch (Exception e) {
                activity.runOnUiThread(() -> {
                    progress.dismiss();
                    new AlertDialog.Builder(activity)
                        .setTitle("UPDATE CHECK FAILED")
                        .setMessage(e.getMessage() == null
                            ? "Could not check for updates."
                            : e.getMessage())
                        .setPositiveButton("OK", null)
                        .show();
                });
            }
        }).start();
    }

    private static void install(Activity activity, File apk) {
        if (Build.VERSION.SDK_INT >= 26
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity)
                .setTitle("ALLOW INSTALLATION")
                .setMessage(
                    "Allow FINDROID X23 to install updates. " +
                    "Return here and tap CHECK FOR UPDATES again.")
                .setPositiveButton("OPEN SETTINGS", (d, w) -> {
                    Intent intent = new Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                    activity.startActivity(intent);
                })
                .setNegativeButton("CANCEL", null)
                .show();
            return;
        }

        try {
            PackageInstaller installer =
                activity.getPackageManager().getPackageInstaller();

            PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);

            params.setAppPackageName(activity.getPackageName());

            int sessionId = installer.createSession(params);
            PackageInstaller.Session session =
                installer.openSession(sessionId);

            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite(
                    "findroid-update", 0, apk.length())) {
                byte[] data = new byte[8192];
                int n;
                while ((n = in.read(data)) != -1) {
                    out.write(data, 0, n);
                }
                session.fsync(out);
            }

            Intent callback = new Intent(
                activity, UpdateInstallReceiver.class);

            PendingIntent pending = PendingIntent.getBroadcast(
                activity,
                sessionId,
                callback,
                PendingIntent.FLAG_UPDATE_CURRENT |
                    PendingIntent.FLAG_IMMUTABLE);

            session.commit(pending.getIntentSender());

            Toast.makeText(
                activity,
                "Opening Android installer...",
                Toast.LENGTH_LONG).show();

        } catch (Exception e) {
            new AlertDialog.Builder(activity)
                .setTitle("INSTALLATION ERROR")
                .setMessage(e.getMessage())
                .setPositiveButton("OK", null)
                .show();
        }
    }
}
