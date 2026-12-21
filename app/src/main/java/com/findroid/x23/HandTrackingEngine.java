
package com.findroid.x23;

import android.content.Context;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public class HandTrackingEngine {

    private Interpreter palmDetector;
    private Interpreter handLandmarker;
    private Interpreter gestureEmbedder;
    private Interpreter gestureClassifier;

    private boolean ready = false;

    private ByteBuffer loadModel(
            Context context, String filename) throws Exception {

        InputStream input =
                context.getAssets().open(filename);

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        byte[] data = new byte[8192];
        int count;

        while ((count = input.read(data)) != -1) {
            output.write(data, 0, count);
        }

        input.close();

        ByteBuffer buffer = ByteBuffer.allocateDirect(
                output.size());

        buffer.order(ByteOrder.nativeOrder());
        buffer.put(output.toByteArray());
        buffer.rewind();

        return buffer;
    }

    public boolean initialize(Context context) {

        close();

        try {
            palmDetector = new Interpreter(
                    loadModel(context, "hand_detection.tflite"));

            handLandmarker = new Interpreter(
                    loadModel(context, "hand_landmark_full.tflite"));

            gestureEmbedder = new Interpreter(
                    loadModel(context, "gesture_embedder.tflite"));

            gestureClassifier = new Interpreter(
                    loadModel(context,
                            "canned_gesture_classifier.tflite"));

            ready = true;
            return true;

        } catch (Exception e) {
            close();
            return false;
        }
    }

    public boolean isReady() {
        return ready;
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

    public String getStatus() {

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

    public String getModelInformation() {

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

        return report.toString();
    }

    public void close() {

        ready = false;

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
