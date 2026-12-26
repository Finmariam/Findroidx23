
package com.findroid.x23;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.Locale;

public class GestureActivity extends Activity {

    private static final int CAMERA_REQUEST = 100;
    private static final long FRAME_INTERVAL = 800;

    private TextureView cameraView;
    private TextView status;
    private ScrollView reportScroll;

    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private Surface previewSurface;

    private Handler backgroundHandler;
    private HandlerThread backgroundThread;

    private HandTrackingEngine handEngine;

    private volatile boolean cameraRequested = false;
    private volatile boolean cameraOpening = false;
    private volatile boolean processingFrame = false;

    private long lastFrameTime = 0;

    private void showStatus(String message) {
        runOnUiThread(() -> {
            if (status != null) {
                status.setText(message);

                if (reportScroll != null) {
                    reportScroll.scrollTo(0, 0);
                }
            }
        });
    }

    private final TextureView.SurfaceTextureListener
            textureListener = new TextureView.SurfaceTextureListener() {

        @Override
        public void onSurfaceTextureAvailable(
                SurfaceTexture surface, int width, int height) {
            if (cameraRequested) openCamera();
        }

        @Override
        public void onSurfaceTextureSizeChanged(
                SurfaceTexture surface, int width, int height) {
        }

        @Override
        public boolean onSurfaceTextureDestroyed(
                SurfaceTexture surface) {
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(
                SurfaceTexture surface) {
            processCameraFrame();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(14, 14, 14, 14);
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
        subtitle.setPadding(0, 8, 0, 12);

        cameraView = new TextureView(this);

        LinearLayout.LayoutParams cameraParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0, 1.3f);

        status = new TextView(this);
        status.setTextColor(Color.GREEN);
        status.setTextSize(13);
        status.setGravity(Gravity.TOP | Gravity.START);
        status.setPadding(10, 10, 10, 10);
        status.setMovementMethod(
                ScrollingMovementMethod.getInstance());

        reportScroll = new ScrollView(this);
        reportScroll.setFillViewport(true);
        reportScroll.setBackgroundColor(Color.rgb(5, 20, 38));
        reportScroll.addView(status);

        LinearLayout.LayoutParams reportParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0, 1f);

        Button activate = new Button(this);
        activate.setText("ACTIVATE FRONT CAMERA");
        activate.setOnClickListener(v -> requestCamera());

        Button stop = new Button(this);
        stop.setText("STOP CAMERA");
        stop.setOnClickListener(v -> {
            cameraRequested = false;
            closeCamera();
            showStatus("CAMERA STOPPED\n\nAI MODELS REMAIN LOADED");
        });

        Button back = new Button(this);
        back.setText("BACK TO DASHBOARD");
        back.setOnClickListener(v -> finish());

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(cameraView, cameraParams);
        layout.addView(reportScroll, reportParams);
        layout.addView(activate);
        layout.addView(stop);
        layout.addView(back);

        setContentView(layout);

        handEngine = new HandTrackingEngine();

        if (handEngine.initialize(this)) {
            showStatus(handEngine.getModelInformation());
        } else {
            showStatus("AI ENGINE INITIALIZATION FAILED");
        }

        cameraView.setSurfaceTextureListener(textureListener);
    }

    private void requestCamera() {

        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{Manifest.permission.CAMERA},
                    CAMERA_REQUEST);
            return;
        }

        cameraRequested = true;

        if (cameraView.isAvailable()) {
            openCamera();
        } else {
            showStatus("PREPARING CAMERA...");
        }
    }

    private void openCamera() {

        if (!cameraRequested ||
                cameraView == null ||
                !cameraView.isAvailable() ||
                backgroundHandler == null ||
                cameraDevice != null ||
                cameraOpening) {
            return;
        }

        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        cameraOpening = true;
        showStatus("SEARCHING FOR FRONT CAMERA...");

        try {
            CameraManager manager =
                    (CameraManager) getSystemService(
                            Context.CAMERA_SERVICE);

            String cameraId = null;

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
                cameraOpening = false;
                showStatus("FRONT CAMERA NOT FOUND");
                return;
            }

            manager.openCamera(
                    cameraId,
                    new CameraDevice.StateCallback() {

                @Override
                public void onOpened(CameraDevice camera) {

                    cameraOpening = false;

                    if (!cameraRequested || isFinishing()) {
                        camera.close();
                        return;
                    }

                    cameraDevice = camera;
                    startPreview();
                }

                @Override
                public void onDisconnected(CameraDevice camera) {

                    cameraOpening = false;
                    camera.close();

                    if (cameraDevice == camera) {
                        cameraDevice = null;
                    }

                    showStatus("CAMERA DISCONNECTED");
                }

                @Override
                public void onError(
                        CameraDevice camera, int error) {

                    cameraOpening = false;
                    camera.close();

                    if (cameraDevice == camera) {
                        cameraDevice = null;
                    }

                    showStatus("CAMERA ERROR: " + error);
                }

            }, backgroundHandler);

        } catch (Exception e) {
            cameraOpening = false;
            showStatus("CAMERA ERROR: " + e.getMessage());
        }
    }

    private void startPreview() {

        try {
            if (cameraDevice == null ||
                    cameraView == null ||
                    !cameraView.isAvailable()) {
                return;
            }

            SurfaceTexture texture =
                    cameraView.getSurfaceTexture();

            if (texture == null) {
                showStatus("CAMERA SURFACE NOT READY");
                return;
            }

            texture.setDefaultBufferSize(640, 480);
            previewSurface = new Surface(texture);

            CaptureRequest.Builder builder =
                    cameraDevice.createCaptureRequest(
                            CameraDevice.TEMPLATE_PREVIEW);

            builder.addTarget(previewSurface);

            cameraDevice.createCaptureSession(
                    Arrays.asList(previewSurface),
                    new CameraCaptureSession.StateCallback() {

                @Override
                public void onConfigured(
                        CameraCaptureSession session) {

                    if (cameraDevice == null ||
                            !cameraRequested) {
                        session.close();
                        return;
                    }

                    captureSession = session;

                    try {
                        builder.set(
                                CaptureRequest.CONTROL_MODE,
                                CameraMetadata.CONTROL_MODE_AUTO);

                        session.setRepeatingRequest(
                                builder.build(),
                                null,
                                backgroundHandler);

                        lastFrameTime = 0;

                        showStatus(
                                "FRONT CAMERA ACTIVE\n\n"
                                + "GESTURE RECOGNITION: READY\n"
                                + "WAITING FOR HAND...");

                    } catch (Exception e) {
                        showStatus(
                                "PREVIEW ERROR: " + e.getMessage());
                    }
                }

                @Override
                public void onConfigureFailed(
                        CameraCaptureSession session) {
                    session.close();
                    showStatus("PREVIEW CONFIGURATION FAILED");
                }

            }, backgroundHandler);

        } catch (Exception e) {
            showStatus("PREVIEW ERROR: " + e.getMessage());
        }
    }

    private void processCameraFrame() {

        if (!cameraRequested ||
                !isActivityReady() ||
                processingFrame ||
                backgroundHandler == null ||
                handEngine == null ||
                !handEngine.isPalmDetectionReady()) {
            return;
        }

        long now = System.currentTimeMillis();

        if (now - lastFrameTime < FRAME_INTERVAL) {
            return;
        }

        lastFrameTime = now;

        Bitmap frame = null;

        try {
            frame = cameraView.getBitmap(320, 240);

            if (frame == null) return;

            processingFrame = true;

            final Bitmap capturedFrame = frame;

            backgroundHandler.post(() -> {

                try {
                    if (!cameraRequested || handEngine == null) {
                        return;
                    }

                    HandTrackingEngine.GestureResult result =
                            handEngine.detectGesture(capturedFrame);

                    if (!cameraRequested) return;

                    if (result == null) {

                        String diagnostic = handEngine.getLastError();

                        if (diagnostic == null || diagnostic.trim().isEmpty()) {
                            diagnostic = "NO HAND DETECTED";
                        }

                        showStatus(
                                "FRONT CAMERA ACTIVE\n\n"
                                + "DETECTION STATUS:\n"
                                + diagnostic + "\n\n"
                                + "PLACE YOUR HAND IN FRONT "
                                + "OF THE CAMERA\n\n"
                                + "GESTURE RECOGNITION: WAITING");

                    } else {

                        StringBuilder report = new StringBuilder();

                        report.append("FRONT CAMERA ACTIVE\n\n");
                        report.append("HAND DETECTED\n\n");

                        report.append("PREDICTED GESTURE:\n");
                        report.append(result.label);
                        report.append("\n\n");

                        report.append("GESTURE CONFIDENCE: ");
                        report.append(String.format(
                                Locale.US,
                                "%.2f%%",
                                result.confidence * 100f));
                        report.append("\n\n");

                        report.append("GESTURE SCORES\n");

                        for (int i = 0;
                                i < result.scores.length;
                                i++) {

                            report.append("CLASS ");
                            report.append(i);
                            report.append(": ");

                            report.append(String.format(
                                    Locale.US,
                                    "%.4f",
                                    result.scores[i]));

                            report.append("\n");
                        }

                        report.append("\n");
                        report.append("PALM DETECTOR: RUNNING\n");
                        report.append("HAND LANDMARK MODEL: RUNNING\n");
                        report.append("GESTURE EMBEDDER: RUNNING\n");
                        report.append("GESTURE CLASSIFIER: RUNNING\n\n");

                        report.append(
                                "GESTURE ACTIONS: NOT ACTIVATED");

                        showStatus(report.toString());
                    }

                } catch (Exception e) {

                    showStatus(
                            "GESTURE RECOGNITION ERROR\n\n"
                            + e.getMessage());

                } finally {

                    if (!capturedFrame.isRecycled()) {
                        capturedFrame.recycle();
                    }

                    processingFrame = false;
                }
            });

        } catch (Exception e) {

            if (frame != null && !frame.isRecycled()) {
                frame.recycle();
            }

            processingFrame = false;

            showStatus(
                    "FRAME CAPTURE ERROR\n\n"
                    + e.getMessage());
        }
    }

    private boolean isActivityReady() {
        return !isFinishing() &&
                cameraView != null &&
                cameraView.isAvailable();
    }

    private void startBackgroundThread() {

        if (backgroundThread != null) return;

        backgroundThread =
                new HandlerThread("FindroidCamera");

        backgroundThread.start();

        backgroundHandler =
                new Handler(backgroundThread.getLooper());
    }

    private void stopBackgroundThread() {

        if (backgroundThread == null) return;

        backgroundThread.quitSafely();

        try {
            backgroundThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        backgroundThread = null;
        backgroundHandler = null;
    }

    private void closeCamera() {

        try {
            if (captureSession != null) {
                captureSession.close();
                captureSession = null;
            }

            if (cameraDevice != null) {
                cameraDevice.close();
                cameraDevice = null;
            }

            if (previewSurface != null) {
                previewSurface.release();
                previewSurface = null;
            }

        } catch (Exception e) {
            showStatus("CAMERA CLOSING");
        }

        cameraOpening = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        startBackgroundThread();
    }

    @Override
    protected void onPause() {

        cameraRequested = false;
        closeCamera();
        stopBackgroundThread();

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        cameraRequested = false;
        closeCamera();

        if (handEngine != null) {
            handEngine.close();
            handEngine = null;
        }

        super.onDestroy();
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
                    grantResults[0] ==
                    PackageManager.PERMISSION_GRANTED) {

                cameraRequested = true;
                openCamera();

            } else {
                showStatus("CAMERA ACCESS DENIED");
            }
        }
    }
}
