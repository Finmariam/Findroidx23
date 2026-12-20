
package com.findroid.x23;

import android.content.Context;
import org.tensorflow.lite.Interpreter;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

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

    public static String checkModels(Context context) {

        Interpreter detector = null;
        Interpreter landmark = null;

        try {
            detector = new Interpreter(
                    loadAsset(context, "hand_detection.tflite"));

            landmark = new Interpreter(
                    loadAsset(context, "hand_landmark_full.tflite"));

            int[] detectorInput =
                    detector.getInputTensor(0).shape();

            int[] landmarkInput =
                    landmark.getInputTensor(0).shape();

            detector.close();
            landmark.close();

            return "HAND MODELS LOADED SUCCESSFULLY\n\n"
                    + "Detector input: "
                    + java.util.Arrays.toString(detectorInput)
                    + "\nLandmark input: "
                    + java.util.Arrays.toString(landmarkInput);

        } catch (Exception e) {

            if (detector != null) detector.close();
            if (landmark != null) landmark.close();

            return "MODEL ERROR:\n" + e.getMessage();
        }
    }
}
