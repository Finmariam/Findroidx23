
package com.findroid.x23;

import android.app.Activity;
import android.os.Bundle;
import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class GestureActivity extends Activity {

    private static final int CAMERA_REQUEST = 100;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(28, 30, 28, 30);
        layout.setBackgroundColor(Color.rgb(3, 12, 30));

        TextView title = new TextView(this);
        title.setText("FINDROID X23");
        title.setTextColor(Color.CYAN);
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(this);
        subtitle.setText("AIR GESTURE CONTROL");
        subtitle.setTextColor(Color.WHITE);
        subtitle.setTextSize(17);
        subtitle.setGravity(Gravity.CENTER);

        status = new TextView(this);
        status.setText("CAMERA STANDBY");
        status.setTextColor(Color.GREEN);
        status.setTextSize(18);
        status.setGravity(Gravity.CENTER);
        status.setPadding(10, 35, 10, 35);

        Button activate = new Button(this);
        activate.setText("ACTIVATE CAMERA");

        activate.setOnClickListener(v -> requestCamera());

        Button back = new Button(this);
        back.setText("BACK TO DASHBOARD");
        back.setOnClickListener(v -> finish());

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(status);
        layout.addView(activate);
        layout.addView(back);

        setContentView(layout);
    }

    private void requestCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.CAMERA},
                CAMERA_REQUEST
            );

        } else {
            status.setText("CAMERA PERMISSION GRANTED");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode, permissions, grantResults);

        if (requestCode == CAMERA_REQUEST) {
            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                status.setText("CAMERA PERMISSION GRANTED");
            } else {
                status.setText("CAMERA ACCESS DENIED");
            }
        }
    }
}
