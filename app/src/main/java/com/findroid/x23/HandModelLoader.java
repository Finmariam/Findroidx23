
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

        ByteBuffer buffer = ByteBuffer.allocateDirect(bytes.length);
        buffer.order(ByteOrder.nativeOrder());
        buffer.put(bytes);
        buffer.rewind();

        return buffer;
    }

    private static String describe(Interpreter model) {

        StringBuilder result = new StringBuilder();

        result.append("INPUTS:\n");

        for (int i = 0; i < model.getInputTensorCount(); i++) {
            result.append(Arrays.toString(
                    model.getInputTensor(i).shape()));
            result.append("\n");
        }

        result.append("OUTPUTS:\n");

        for (int i = 0; i < model.getOutputTensorCount(); i++) {
            result.append(Arrays.toString(
                    model.getOutputTensor(i).shape()));
            result.append("\n");
        }

        return result.toString();
    }

    public static String checkModels(Context context) {

        Interpreter detector = null;
        Interpreter landmark = null;

        try {
            detector = new Interpreter(
                    loadAsset(context, "hand_detection.tflite"));

            landmark = new Interpreter(
                    loadAsset(context, "hand_landmark_full.tflite"));

            String report =
                    "HAND AI MODEL REPORT\n\n"
                    + "PALM DETECTOR\n"
                    + describe(detector)
                    + "\nHAND LANDMARK MODEL\n"
                    + describe(landmark);

            detector.close();
            landmark.close();

            return report;

        } catch (Exception e) {

            if (detector != null) detector.close();
            if (landmark != null) landmark.close();

            return "MODEL ERROR:\n" + e.toString();
        }
    }
}
