
package com.findroid.x23;

import android.content.Context;
import android.graphics.Bitmap;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;

public class HandTrackingEngine {

    private Interpreter palmDetector;
    private Interpreter handLandmarker;
    private Interpreter gestureEmbedder;
    private Interpreter gestureClassifier;

    private PalmDetectionProcessor palmProcessor;

    private boolean ready = false;

    private ByteBuffer loadModel(
            Context context,
            String filename) throws Exception {

        InputStream input =
                context.getAssets().open(filename);

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        byte[] data = new byte[8192];
        int count;

        try {
            while ((count = input.read(data)) != -1) {
                output.write(data, 0, count);
            }
        } finally {
            input.close();
        }

        ByteBuffer buffer = ByteBuffer.allocateDirect(
                output.size());

        buffer.order(ByteOrder.nativeOrder());
        buffer.put(output.toByteArray());
        buffer.rewind();

        return buffer;
    }

    public synchronized boolean initialize(Context context) {

        close();

        try {

            palmDetector = new Interpreter(
                    loadModel(
                            context,
                            "hand_detection.tflite"));

            handLandmarker = new Interpreter(
                    loadModel(
                            context,
                            "hand_landmark_full.tflite"));

            gestureEmbedder = new Interpreter(
                    loadModel(
                            context,
                            "gesture_embedder.tflite"));

            gestureClassifier = new Interpreter(
                    loadModel(
                            context,
                            "canned_gesture_classifier.tflite"));

            // Connect the palm detector processor.
            palmProcessor =
                    new PalmDetectionProcessor(palmDetector);

            if (palmProcessor.getAnchorCount() != 2016) {
                throw new IllegalStateException(
                        "Palm detector anchor count is incorrect");
            }

            ready = true;

            return true;

        } catch (Exception e) {

            close();

            return false;
        }
    }

    public synchronized boolean isReady() {
        return ready;
    }

    // Check whether palm detection is connected.
    public synchronized boolean isPalmDetectionReady() {

        return ready
                && palmProcessor != null;
    }

    // Get the number of generated palm detector anchors.
    public synchronized int getPalmAnchorCount() {

        if (palmProcessor == null) {
            return 0;
        }

        return palmProcessor.getAnchorCount();
    }

    // Detect the strongest palm in a camera bitmap.
    public synchronized PalmDetectionProcessor.Detection
    detectPalm(Bitmap bitmap) {

        if (!ready || palmProcessor == null) {
            return null;
        }

        if (bitmap == null || bitmap.isRecycled()) {
            return null;
        }

        return palmProcessor.detect(bitmap);
    }

    // Detect all palms in a camera bitmap.
    public synchronized List<PalmDetectionProcessor.Detection>
    detectPalms(Bitmap bitmap) {

        if (!ready || palmProcessor == null) {
            return java.util.Collections.emptyList();
        }

        if (bitmap == null || bitmap.isRecycled()) {
            return java.util.Collections.emptyList();
        }

        return palmProcessor.detectAll(bitmap);
    }

    private String inspectTensor(
            String direction,
            int index,
            Tensor tensor) {

        Tensor.QuantizationParams quant =
                tensor.quantizationParams();

        return direction + " " + index
                + "\nShape: "
                + Arrays.toString(tensor.shape())
                + "\nType: " + tensor.dataType()
                + "\nQuantization scale: "
                + quant.getScale()
                + "\nQuantization zero point: "
                + quant.getZeroPoint()
                + "\n\n";
    }

    private String inspectModel(
            String name,
            Interpreter interpreter) {

        StringBuilder report = new StringBuilder();

        report.append("========== ")
                .append(name)
                .append(" ==========\n\n");

        report.append("INPUTS\n");

        for (int i = 0;
             i < interpreter.getInputTensorCount(); i++) {

            report.append(inspectTensor(
                    "Input",
                    i,
                    interpreter.getInputTensor(i)));
        }

        report.append("OUTPUTS\n");

        for (int i = 0;
             i < interpreter.getOutputTensorCount(); i++) {

            report.append(inspectTensor(
                    "Output",
                    i,
                    interpreter.getOutputTensor(i)));
        }

        return report.toString();
    }

    public synchronized String getStatus() {

        if (!ready) {
            return "HAND AI ENGINE NOT READY";
        }

        return "FINDROID X23 AI ENGINE READY\n\n"
                + "PALM DETECTOR: ONLINE\n"
                + "PALM PROCESSOR: "
                + (palmProcessor != null
                        ? "CONNECTED" : "OFFLINE")
                + "\n"
                + "PALM ANCHORS: "
                + getPalmAnchorCount()
                + "\n"
                + "HAND LANDMARKS: ONLINE\n"
                + "GESTURE EMBEDDER: ONLINE\n"
                + "GESTURE CLASSIFIER: ONLINE\n\n"
                + "WAITING FOR CAMERA FRAMES";
    }

    public synchronized String getModelInformation() {

        if (!ready) {
            return "AI ENGINE NOT INITIALIZED";
        }

        StringBuilder report = new StringBuilder();

        report.append(inspectModel(
                "PALM DETECTOR",
                palmDetector));

        report.append(inspectModel(
                "HAND LANDMARK MODEL",
                handLandmarker));

        report.append(inspectModel(
                "GESTURE EMBEDDER",
                gestureEmbedder));

        report.append(inspectModel(
                "GESTURE CLASSIFIER",
                gestureClassifier));

        report.append("========== PALM PROCESSOR ==========\n\n");

        report.append("Processor: ")
                .append(palmProcessor != null
                        ? "CONNECTED" : "OFFLINE")
                .append("\n");

        report.append("Anchor count: ")
                .append(getPalmAnchorCount())
                .append("\n");

        report.append("Detection threshold: 0.5\n");
        report.append("NMS threshold: 0.3\n");

        return report.toString();
    }

    public synchronized void close() {

        ready = false;

        palmProcessor = null;

        if (palmDetector != null) {
            palmDetector.close();
            palmDetector = null;
        }

        if (handLandmarker != null) {
            handLandmarker.close();
            handLandmarker = null;
        }

        if (gestureEmbedder != null) {
            gestureEmbedder.close();
            gestureEmbedder = null;
        }

        if (gestureClassifier != null) {
            gestureClassifier.close();
            gestureClassifier = null;
        }
    }
}
