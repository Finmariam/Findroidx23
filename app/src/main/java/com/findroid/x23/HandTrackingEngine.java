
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
import java.util.HashMap;
import java.util.Map;
import java.util.Collections;
import java.util.List;

public class HandTrackingEngine {

    private static final int HAND_SIZE = 224;
    private static final float PRESENCE_THRESHOLD = 0.5f;

    private Interpreter palmDetector;
    private Interpreter handLandmarker;
    private Interpreter gestureEmbedder;
    private Interpreter gestureClassifier;

    private PalmDetectionProcessor palmProcessor;

    private boolean ready = false;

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

        public float[][] landmarks = new float[21][3];

        public float[][] worldLandmarks = new float[21][3];

        public PalmDetectionProcessor.Detection palm;

        public void printSummary() {
        }
    }

    public static class GestureResult {

        public String label;
        public float confidence;

        public float[] scores = new float[8];

        public HandLandmarkResult hand;
    }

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
                    loadModel(context, "hand_detection.tflite"));

            handLandmarker = new Interpreter(
                    loadModel(context, "hand_landmark_full.tflite"));

            gestureEmbedder = new Interpreter(
                    loadModel(context, "gesture_embedder.tflite"));

            gestureClassifier = new Interpreter(
                    loadModel(context, "canned_gesture_classifier.tflite"));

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

        return palmProcessor.detect(bitmap);
    }

    public synchronized List<PalmDetectionProcessor.Detection>
    detectPalms(Bitmap bitmap) {

        if (!ready || palmProcessor == null
                || bitmap == null || bitmap.isRecycled()) {
            return Collections.emptyList();
        }

        return palmProcessor.detectAll(bitmap);
    }

    private float[][][][] prepareHandInput(Bitmap bitmap) {

        Bitmap resized = Bitmap.createScaledBitmap(
                bitmap,
                HAND_SIZE,
                HAND_SIZE,
                true);

        float[][][][] input =
                new float[1][HAND_SIZE][HAND_SIZE][3];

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

        if (resized != bitmap) {
            resized.recycle();
        }

        return input;
    }

    public synchronized HandLandmarkResult detectHand(
            Bitmap source) {

        if (!ready || palmProcessor == null
                || handLandmarker == null
                || source == null
                || source.isRecycled()) {
            return null;
        }

        PalmDetectionProcessor.Detection palm =
                palmProcessor.detect(source);

        if (palm == null) {
            return null;
        }

        Bitmap handCrop =
                palmProcessor.createHandCrop(source, palm);

        if (handCrop == null) {
            return null;
        }

        try {

            float[][][][] input =
                    prepareHandInput(handCrop);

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
            result.presenceScore = presenceOutput[0][0];
            result.handednessScore = handednessOutput[0][0];

            result.handPresent =
                    result.presenceScore >= PRESENCE_THRESHOLD;

            if (!result.handPresent) {
                return result;
            }

            for (int i = 0; i < 21; i++) {

                int offset = i * 3;

                result.landmarks[i][0] =
                        landmarkOutput[0][offset] / HAND_SIZE;

                result.landmarks[i][1] =
                        landmarkOutput[0][offset + 1] / HAND_SIZE;

                result.landmarks[i][2] =
                        landmarkOutput[0][offset + 2] / HAND_SIZE;

                result.worldLandmarks[i][0] =
                        worldOutput[0][offset];

                result.worldLandmarks[i][1] =
                        worldOutput[0][offset + 1];

                result.worldLandmarks[i][2] =
                        worldOutput[0][offset + 2];
            }

            return result;

        } finally {

            if (!handCrop.isRecycled()) {
                handCrop.recycle();
            }
        }
    }

    public synchronized GestureResult detectGesture(
            Bitmap source) {

        if (!ready ||
                gestureEmbedder == null ||
                gestureClassifier == null ||
                source == null ||
                source.isRecycled()) {
            return null;
        }

        HandLandmarkResult hand = detectHand(source);

        if (hand == null || !hand.handPresent) {
            return null;
        }

        float[][][] screenInput = new float[1][21][3];

        float[][] handednessInput = new float[1][1];

        float[][][] worldInput = new float[1][21][3];

        for (int i = 0; i < 21; i++) {

            for (int j = 0; j < 3; j++) {

                screenInput[0][i][j] =
                        hand.landmarks[i][j];

                worldInput[0][i][j] =
                        hand.worldLandmarks[i][j];
            }
        }

        handednessInput[0][0] =
                hand.handednessScore;

        float[][] embedding = new float[1][128];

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

        float[][] classification = new float[1][8];

        gestureClassifier.run(
                embedding,
                classification);

        int bestIndex = 0;

        for (int i = 1; i < 8; i++) {

            if (classification[0][i] >
                    classification[0][bestIndex]) {

                bestIndex = i;
            }
        }

        GestureResult result = new GestureResult();

        result.hand = hand;
        result.label = GESTURE_LABELS[bestIndex];

        result.confidence =
                classification[0][bestIndex];

        System.arraycopy(
                classification[0],
                0,
                result.scores,
                0,
                8);

        return result;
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
                "PALM DETECTOR", palmDetector));

        report.append(inspectModel(
                "HAND LANDMARK MODEL", handLandmarker));

        report.append(inspectModel(
                "GESTURE EMBEDDER", gestureEmbedder));

        report.append(inspectModel(
                "GESTURE CLASSIFIER", gestureClassifier));

        report.append("========== PALM PROCESSOR ==========\n\n");

        report.append("Processor: CONNECTED\n");
        report.append("Anchor count: ")
                .append(getPalmAnchorCount())
                .append("\n");

        report.append("Detection threshold: 0.5\n");
        report.append("NMS threshold: 0.3\n");

        report.append("\nHAND LANDMARK PROCESSOR: READY\n");
        report.append("Landmarks: 21\n");
        report.append("Input size: 224 x 224\n");

        report.append("\nGESTURE PROCESSOR: READY\n");
        report.append("Embedding size: 128\n");
        report.append("Classification outputs: 8\n");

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
