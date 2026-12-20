
package com.findroid.x23;

import android.content.Context;

import org.tensorflow.lite.Interpreter;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public class HandModelLoader {

    private static ByteBuffer loadAsset(
            Context context, String name) throws Exception {

        InputStream input = context.getAssets().open(name);
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        byte[] data = new byte[8192];
        int count;

        while ((count = input.read(data)) != -1) {
            output.write(data, 0, count);
        }

        input.close();

        byte[] bytes = output.toByteArray();

        ByteBuffer buffer =
                ByteBuffer.allocateDirect(bytes.length);

        buffer.order(ByteOrder.nativeOrder());
        buffer.put(bytes);
        buffer.rewind();

        return buffer;
    }

    private static String describe(Interpreter model) {

        StringBuilder result = new StringBuilder();

        result.append("INPUTS:\n");

        for (int i = 0;
             i < model.getInputTensorCount(); i++) {

            result.append("Input ")
                    .append(i)
                    .append(": ")
                    .append(Arrays.toString(
                            model.getInputTensor(i).shape()))
                    .append("\n");
        }

        result.append("OUTPUTS:\n");

        for (int i = 0;
             i < model.getOutputTensorCount(); i++) {

            result.append("Output ")
                    .append(i)
                    .append(": ")
                    .append(Arrays.toString(
                            model.getOutputTensor(i).shape()))
                    .append("\n");
        }

        return result.toString();
    }

    public static String checkModels(Context context) {

        Interpreter detector = null;
        Interpreter landmark = null;
        Interpreter embedder = null;
        Interpreter classifier = null;

        try {

            detector = new Interpreter(
                    loadAsset(context,
                            "hand_detection.tflite"));

            landmark = new Interpreter(
                    loadAsset(context,
                            "hand_landmark_full.tflite"));

            embedder = new Interpreter(
                    loadAsset(context,
                            "gesture_embedder.tflite"));

            classifier = new Interpreter(
                    loadAsset(context,
                            "canned_gesture_classifier.tflite"));

            String report =
                    "FINDROID X23 AI SYSTEM\n\n"

                    + "1. PALM DETECTOR\n"
                    + describe(detector)

                    + "\n2. HAND LANDMARK MODEL\n"
                    + describe(landmark)

                    + "\n3. GESTURE EMBEDDER\n"
                    + describe(embedder)

                    + "\n4. GESTURE CLASSIFIER\n"
                    + describe(classifier)

                    + "\nALL FOUR MODELS LOADED.";

            return report;

        } catch (Exception e) {

            return "AI MODEL ERROR:\n" + e.toString();

        } finally {

            if (detector != null) detector.close();
            if (landmark != null) landmark.close();
            if (embedder != null) embedder.close();
            if (classifier != null) classifier.close();
        }
    }
}
