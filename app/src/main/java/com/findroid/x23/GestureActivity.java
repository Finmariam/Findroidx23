
package com.findroid.x23;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.FrameLayout;

import java.util.Arrays;

public class GestureActivity extends Activity {

    private static final int CAMERA_REQUEST = 100;

    private TextureView cameraView;
    private TextView status;

    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private Handler backgroundHandler;
    private HandlerThread backgroundThread;

    private String cameraId;

    private final TextureView.SurfaceTextureListener textureListener =
        new TextureView.SurfaceTextureListener() {

        @Override
        public void onSurfaceTextureAvailable(
                SurfaceTexture surface, int width, int height) {
            openCamera();
        }

        @Override
        public void onSurfaceTextureSizeChanged(
                SurfaceTexture surface, int width, int height) {
        }

        @Override
        public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(SurfaceTexture surface) {
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(20, 20, 20, 20);
        layout.setBackgroundColor(Color.rgb(3, 12, 30));

        TextView title = new TextView(this);
        title.setText("FINDROID X23");
        title.setTextColor(Color.CYAN);
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);

        TextView subtitle = new TextView(this);
        subtitle.setText("AIR GESTURE CONTROL");
        subtitle.setTextColor(Color.WHITE);
        subtitle.setTextSize(16);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 8, 0, 15);

        cameraView = new TextureView(this);
        cameraView.setBackgroundColor(Color.BLACK);

        LinearLayout.LayoutParams cameraParams =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);

        status = new TextView(this);
        status.setText("CAMERA STANDBY");
        status.setTextColor(Color.GREEN);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(5, 15, 5, 15);

        Button activate = new Button(this);
        activate.setText("ACTIVATE FRONT CAMERA");
        activate.setOnClickListener(v -> requestCamera());

        Button back = new Button(this);
        back.setText("BACK TO DASHBOARD");
        back.setOnClickListener(v -> finish());

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(cameraView, cameraParams);
        layout.addView(status);
        layout.addView(activate);
        layout.addView(back);

        setContentView(layout);

        cameraView.setSurfaceTextureListener(textureListener);
    }

    private void requestCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.CAMERA},
                CAMERA_REQUEST
            );

        } else {
            openCamera();
        }
    }

    private void openCamera() {
        if (cameraView == null || !cameraView.isAvailable()) return;

        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) return;

        try {
            CameraManager manager =
                (CameraManager) getSystemService(Context.CAMERA_SERVICE);

            cameraId = null;

            for (String id : manager.getCameraIdList()) {
                CameraCharacteristics characteristics =
                    manager.getCameraCharacteristics(id);

                Integer facing = characteristics.get(
                    CameraCharacteristics.LENS_FACING);

                if (facing != null &&
                    facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    cameraId = id;
                    break;
                }
            }

            if (cameraId == null) {
                status.setText("FRONT CAMERA NOT FOUND");
                return;
            }

            status.setText("STARTING FRONT CAMERA...");

            manager.openCamera(cameraId, new CameraDevice.StateCallback() {

                @Override
                public void onOpened(CameraDevice camera) {
                    cameraDevice = camera;
                    startPreview();
                }

                @Override
                public void onDisconnected(CameraDevice camera) {
                    camera.close();
                    cameraDevice = null;
                    status.setText("CAMERA DISCONNECTED");
                }

                @Override
                public void onError(CameraDevice camera, int error) {
                    camera.close();
                    cameraDevice = null;
                    status.setText("CAMERA ERROR: " + error);
                }

            }, backgroundHandler);

        } catch (Exception e) {
            status.setText("CAMERA ERROR: " + e.getMessage());
        }
    }

    private void startPreview() {
        try {
            SurfaceTexture texture = cameraView.getSurfaceTexture();

            if (texture == null || cameraDevice == null) return;

            texture.setDefaultBufferSize(640, 480);

            Surface surface = new Surface(texture);

            CaptureRequest.Builder builder =
                cameraDevice.createCaptureRequest(
                    CameraDevice.TEMPLATE_PREVIEW);

            builder.addTarget(surface);

            cameraDevice.createCaptureSession(
                Arrays.asList(surface),
                new CameraCaptureSession.StateCallback() {

                @Override
                public void onConfigured(CameraCaptureSession session) {
                    if (cameraDevice == null) return;

                    captureSession = session;

                    try {
                        builder.set(
                            CaptureRequest.CONTROL_MODE,
                            CameraMetadata.CONTROL_MODE_AUTO);

                        session.setRepeatingRequest(
                            builder.build(), null, backgroundHandler);

                        runOnUiThread(() ->
                            status.setText("FRONT CAMERA ACTIVE"));
                    } catch (Exception e) {
                        runOnUiThread(() ->
                            status.setText("PREVIEW ERROR"));
                    }
                }

                @Override
                public void onConfigureFailed(
                        CameraCaptureSession session) {
                    status.setText("PREVIEW CONFIGURATION FAILED");
                }

            }, backgroundHandler);

        } catch (Exception e) {
            status.setText("PREVIEW ERROR");
        }
    }

    private void startBackgroundThread() {
        backgroundThread = new HandlerThread("FindroidCamera");
        backgroundThread.start();
        backgroundHandler = new Handler(backgroundThread.getLooper());
    }

    private void stopBackgroundThread() {
        if (backgroundThread != null) {
            backgroundThread.quitSafely();

            try {
                backgroundThread.join();
                backgroundThread = null;
                backgroundHandler = null;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void closeCamera() {
        if (captureSession != null) {
            captureSession.close();
            captureSession = null;
        }

        if (cameraDevice != null) {
            cameraDevice.close();
            cameraDevice = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        startBackgroundThread();

        if (cameraView != null && cameraView.isAvailable()
                && checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        }
    }

    @Override
    protected void onPause() {
        closeCamera();
        stopBackgroundThread();
        super.onPause();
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
                openCamera();
            } else {
                status.setText("CAMERA ACCESS DENIED");
            }
        }
    }
}
