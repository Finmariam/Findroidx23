
package com.findroid.x23;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HandTrackingEngine {

    private static final int HAND_SIZE = 224;
    private static final float PRESENCE_THRESHOLD = 0.5f;
    private static final int LANDMARK_COUNT = 21;
    private static final int EMBEDDING_SIZE = 128;
    private static final int GESTURE_COUNT = 8;

    private Interpreter palmDetector;
    private Interpreter handLandmarker;
    private Interpreter gestureEmbedder;
    private Interpreter gestureClassifier;

    private PalmDetectionProcessor palmProcessor;

    private boolean ready = false;
    private String lastError = "";

    private static final String[] GESTURE_LABELS = {
            "NONE",
            "CLOSED FIST",
            "OPEN PALM",
            "POINTING UP",
            "THUMB DOWN",
            "THUMB UP",
            "VICTORY",
            "I LOVE YOU"
    };

    public static class HandLandmarkResult {

        public float presenceScore;
        public float handednessScore;
        public boolean handPresent;

        // Landmarks mapped to original camera coordinates.
        public float[][] landmarks =
                new float[LANDMARK_COUNT][3];

        public float[][] worldLandmarks =
                new float[LANDMARK_COUNT][3];

        // Landmarks kept in the 224 x 224 crop coordinate system.
        public float[][] gestureLandmarks =
                new float[LANDMARK_COUNT][3];

        public float[][] gestureWorldLandmarks =
                new float[LANDMARK_COUNT][3];

        public PalmDetectionProcessor.Detection palm;

        public void printSummary() {
        }
    }

    public static class GestureResult {

        public String label;
        public float confidence;

        public float[] scores = new float[GESTURE_COUNT];

        public HandLandmarkResult hand;
    }

    private ByteBuffer loadModel(
            Context context,
            String filename) throws Exception {

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        try (InputStream input =
                     context.getAssets().open(filename)) {

            byte[] data = new byte[8192];
            int count;

            while ((count = input.read(data)) != -1) {
                output.write(data, 0, count);
            }
        }

        byte[] modelBytes = output.toByteArray();

        ByteBuffer buffer = ByteBuffer.allocateDirect(
                modelBytes.length);

        buffer.order(ByteOrder.nativeOrder());
        buffer.put(modelBytes);
        buffer.rewind();

        return buffer;
    }

    public synchronized boolean initialize(Context context) {

        close();
        lastError = "";

        if (context == null) {
            lastError = "Context is null";
            return false;
        }

        try {

            Context appContext =
                    context.getApplicationContext();

            palmDetector = new Interpreter(
                    loadModel(appContext, "hand_detection.tflite"));

            handLandmarker = new Interpreter(
                    loadModel(appContext, "hand_landmark_full.tflite"));

            gestureEmbedder = new Interpreter(
                    loadModel(appContext, "gesture_embedder.tflite"));

            gestureClassifier = new Interpreter(
                    loadModel(appContext, "canned_gesture_classifier.tflite"));

            palmProcessor =
                    new PalmDetectionProcessor(palmDetector);

            if (palmProcessor.getAnchorCount() != 2016) {
                throw new IllegalStateException(
                        "Incorrect palm anchor count");
            }

            ready = true;
            return true;

        } catch (Exception e) {

            lastError = "INITIALIZATION ERROR: "
                    + e.getClass().getSimpleName()
                    + ": " + e.getMessage();

            close();
            return false;
        }
    }

    public synchronized boolean isReady() {
        return ready;
    }

    public synchronized boolean isPalmDetectionReady() {
        return ready && palmProcessor != null;
    }

    public synchronized int getPalmAnchorCount() {

        if (palmProcessor == null) {
            return 0;
        }

        return palmProcessor.getAnchorCount();
    }

    public synchronized PalmDetectionProcessor.Detection
    detectPalm(Bitmap bitmap) {

        if (!ready || palmProcessor == null
                || bitmap == null || bitmap.isRecycled()) {
            return null;
        }

        try {
            return palmProcessor.detect(bitmap);

        } catch (Exception e) {
            lastError = "PALM DETECTION ERROR: "
                    + e.getMessage();
            return null;
        }
    }

    public synchronized List<PalmDetectionProcessor.Detection>
    detectPalms(Bitmap bitmap) {

        if (!ready || palmProcessor == null
                || bitmap == null || bitmap.isRecycled()) {
            return Collections.emptyList();
        }

        try {
            return palmProcessor.detectAll(bitmap);

        } catch (Exception e) {
            lastError = "PALM DETECTION ERROR: "
                    + e.getMessage();
            return Collections.emptyList();
        }
    }

    private float[][][][] prepareHandInput(Bitmap bitmap) {

        Bitmap resized = Bitmap.createScaledBitmap(
                bitmap,
                HAND_SIZE,
                HAND_SIZE,
                true);

        float[][][][] input =
                new float[1][HAND_SIZE][HAND_SIZE][3];

        try {

            for (int y = 0; y < HAND_SIZE; y++) {

                for (int x = 0; x < HAND_SIZE; x++) {

                    int pixel = resized.getPixel(x, y);

                    input[0][y][x][0] =
                            Color.red(pixel) / 255.0f;

                    input[0][y][x][1] =
                            Color.green(pixel) / 255.0f;

                    input[0][y][x][2] =
                            Color.blue(pixel) / 255.0f;
                }
            }

        } finally {

            if (resized != bitmap
                    && !resized.isRecycled()) {
                resized.recycle();
            }
        }

        return input;
    }

    /*
     * MediaPipe-style object normalization.
     *
     * Landmark 0 becomes the origin.
     * X, Y and Z are divided by the largest X/Y range.
     */
    private void normalizeLandmarks(float[][] landmarks) {

        float originX = landmarks[0][0];
        float originY = landmarks[0][1];
        float originZ = landmarks[0][2];

        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;

        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;

        for (int i = 0; i < LANDMARK_COUNT; i++) {

            landmarks[i][0] -= originX;
            landmarks[i][1] -= originY;
            landmarks[i][2] -= originZ;

            minX = Math.min(minX, landmarks[i][0]);
            maxX = Math.max(maxX, landmarks[i][0]);

            minY = Math.min(minY, landmarks[i][1]);
            maxY = Math.max(maxY, landmarks[i][1]);
        }

        float rangeX = maxX - minX;
        float rangeY = maxY - minY;

        float scale =
                Math.max(rangeX, rangeY) + 0.00001f;

        for (int i = 0; i < LANDMARK_COUNT; i++) {

            landmarks[i][0] /= scale;
            landmarks[i][1] /= scale;
            landmarks[i][2] /= scale;
        }
    }

    public synchronized HandLandmarkResult detectHand(
            Bitmap source) {

        lastError = "";

        if (!ready || palmProcessor == null
                || handLandmarker == null
                || source == null
                || source.isRecycled()) {
            lastError = "HAND DETECTOR NOT READY";
            return null;
        }

        PalmDetectionProcessor.HandCrop handCrop = null;

        try {

            PalmDetectionProcessor.Detection palm =
                    palmProcessor.detect(source);

            if (palm == null) {
                lastError = "NO PALM DETECTED";
                return null;
            }

            handCrop =
                    palmProcessor.createHandCropWithTransform(
                            source, palm);

            if (handCrop == null
                    || handCrop.bitmap == null
                    || handCrop.bitmap.isRecycled()) {
                lastError = "HAND CROP FAILED";
                return null;
            }

            float[][][][] input =
                    prepareHandInput(handCrop.bitmap);

            float[][] landmarkOutput = new float[1][63];
            float[][] presenceOutput = new float[1][1];
            float[][] handednessOutput = new float[1][1];
            float[][] worldOutput = new float[1][63];

            Map<Integer, Object> outputs = new HashMap<>();

            outputs.put(0, landmarkOutput);
            outputs.put(1, presenceOutput);
            outputs.put(2, handednessOutput);
            outputs.put(3, worldOutput);

            handLandmarker.runForMultipleInputsOutputs(
                    new Object[]{input},
                    outputs);

            HandLandmarkResult result =
                    new HandLandmarkResult();

            result.palm = palm;

            result.presenceScore =
                    presenceOutput[0][0];

            result.handednessScore =
                    handednessOutput[0][0];

            result.handPresent =
                    result.presenceScore >= PRESENCE_THRESHOLD;

            if (!result.handPresent) {
                lastError = "HAND PRESENCE TOO LOW: "
                        + result.presenceScore;
                return result;
            }

            for (int i = 0; i < LANDMARK_COUNT; i++) {

                int offset = i * 3;

                float cropX =
                        landmarkOutput[0][offset] / HAND_SIZE;

                float cropY =
                        landmarkOutput[0][offset + 1] / HAND_SIZE;

                float cropZ =
                        (landmarkOutput[0][offset + 2]
                                / HAND_SIZE)
                                * (handCrop.side / source.getWidth());

                // Original camera coordinates for display.
                float[] originalCoordinates =
                        handCrop.toOriginalCoordinates(
                                cropX,
                                cropY,
                                source.getWidth(),
                                source.getHeight());

                result.landmarks[i][0] =
                        originalCoordinates[0];

                result.landmarks[i][1] =
                        originalCoordinates[1];

                result.landmarks[i][2] = cropZ;

                // Image-normalized coordinates for gesture recognition.
                result.gestureLandmarks[i][0] =
                        originalCoordinates[0];
                result.gestureLandmarks[i][1] =
                        originalCoordinates[1];

                result.gestureLandmarks[i][2] = cropZ;

                // Preserve raw world coordinates.
                result.worldLandmarks[i][0] =
                        worldOutput[0][offset];

                result.worldLandmarks[i][1] =
                        worldOutput[0][offset + 1];

                result.worldLandmarks[i][2] =
                        worldOutput[0][offset + 2];

                result.gestureWorldLandmarks[i][0] =
                        worldOutput[0][offset];

                result.gestureWorldLandmarks[i][1] =
                        worldOutput[0][offset + 1];

                result.gestureWorldLandmarks[i][2] =
                        worldOutput[0][offset + 2];
            }

            return result;

        } catch (Exception e) {

            lastError = "HAND LANDMARK ERROR: "
                    + e.getMessage();

            return null;

        } finally {

            if (handCrop != null
                    && handCrop.bitmap != null
                    && !handCrop.bitmap.isRecycled()) {
                handCrop.bitmap.recycle();
            }
        }
    }

    public synchronized GestureResult detectGesture(
            Bitmap source) {

        if (!ready
                || gestureEmbedder == null
                || gestureClassifier == null
                || source == null
                || source.isRecycled()) {
            lastError = "GESTURE ENGINE NOT READY";
            return null;
        }

        try {

            HandLandmarkResult hand =
                    detectHand(source);

            if (hand == null || !hand.handPresent) {
                return null;
            }

            float[][][] screenInput =
                    new float[1][LANDMARK_COUNT][3];

            float[][] handednessInput =
                    new float[1][1];

            float[][][] worldInput =
                    new float[1][LANDMARK_COUNT][3];

            for (int i = 0; i < LANDMARK_COUNT; i++) {

                for (int j = 0; j < 3; j++) {

                    screenInput[0][i][j] =
                            hand.gestureLandmarks[i][j];

                    worldInput[0][i][j] =
                            hand.gestureWorldLandmarks[i][j];
                }
            }

            handednessInput[0][0] =
                    hand.handednessScore;

            float[][] embedding =
                    new float[1][EMBEDDING_SIZE];

            Object[] embedderInputs = {
                    screenInput,
                    handednessInput,
                    worldInput
            };

            Map<Integer, Object> embedderOutputs =
                    new HashMap<>();

            embedderOutputs.put(0, embedding);

            gestureEmbedder.runForMultipleInputsOutputs(
                    embedderInputs,
                    embedderOutputs);

            float[][] classification =
                    new float[1][GESTURE_COUNT];

            gestureClassifier.run(
                    embedding,
                    classification);

            int bestIndex = 0;

            for (int i = 1; i < GESTURE_COUNT; i++) {

                if (classification[0][i]
                        > classification[0][bestIndex]) {

                    bestIndex = i;
                }
            }

            GestureResult result =
                    new GestureResult();

            result.hand = hand;

            result.label =
                    GESTURE_LABELS[bestIndex];

            result.confidence =
                    classification[0][bestIndex];

            System.arraycopy(
                    classification[0],
                    0,
                    result.scores,
                    0,
                    GESTURE_COUNT);

            return result;

        } catch (Exception e) {

            lastError = "GESTURE CLASSIFICATION ERROR: "
                    + e.getMessage();

            return null;
        }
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

        if (interpreter == null) {
            return name + ": NOT LOADED\n\n";
        }

        StringBuilder report =
                new StringBuilder();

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

            if (!lastError.isEmpty()) {
                return "HAND AI ENGINE NOT READY\n\n"
                        + lastError;
            }

            return "HAND AI ENGINE NOT READY";
        }

        return "FINDROID X23 AI ENGINE READY\n\n"
                + "PALM DETECTOR: ONLINE\n"
                + "HAND LANDMARKS: ONLINE\n"
                + "GESTURE EMBEDDER: ONLINE\n"
                + "GESTURE CLASSIFIER: ONLINE\n\n"
                + "WAITING FOR CAMERA FRAMES";
    }

    public synchronized String getLastError() {
        return lastError;
    }

    public synchronized String getModelInformation() {

        if (!ready) {
            return "AI ENGINE NOT INITIALIZED\n\n"
                    + lastError;
        }

        StringBuilder report =
                new StringBuilder();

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

        report.append(
                "========== PALM PROCESSOR ==========\n\n");

        report.append("Processor: CONNECTED\n");
        report.append("Anchor count: ")
                .append(getPalmAnchorCount())
                .append("\n");

        report.append("Detection threshold: 0.5\n");
        report.append("NMS threshold: 0.3\n");

        report.append(
                "\nHAND LANDMARK PROCESSOR: READY\n");

        report.append("Landmarks: 21\n");
        report.append("Input size: 224 x 224\n");
        report.append("Screen Z: crop-to-image width scaling\n");

        report.append(
                "\nGESTURE LANDMARK INPUTS\n");

        report.append("Screen landmarks: normalized original-image coordinates\n");
        report.append("World landmarks: raw metric coordinates\n");
        report.append("Additional normalization: none\n");
        report.append("Handedness: model output\n");

        report.append(
                "\nGESTURE PROCESSOR: READY\n");

        report.append("Embedding size: 128\n");
        report.append("Classification outputs: 8\n");

        if (!lastError.isEmpty()) {
            report.append("\nLAST ERROR:\n")
                    .append(lastError)
                    .append("\n");
        }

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
