
package com.findroid.x23;

import android.graphics.Bitmap;
import android.graphics.Color;

import org.tensorflow.lite.Interpreter;

import java.util.ArrayList;
import java.util.List;

public class PalmDetectionProcessor {

    private static final int SIZE = 192;
    private static final int ANCHOR_COUNT = 2016;
    private static final float SCORE_THRESHOLD = 0.5f;

    private final Interpreter detector;
    private final List<Anchor> anchors;

    public PalmDetectionProcessor(Interpreter detector) {
        if (detector == null) {
            throw new IllegalArgumentException(
                    "Palm detector is null");
        }

        this.detector = detector;
        this.anchors = generateAnchors();

        if (anchors.size() != ANCHOR_COUNT) {
            throw new IllegalStateException(
                    "Expected 2016 anchors, found "
                            + anchors.size());
        }
    }

    public static class Detection {

        public float score;
        public float left;
        public float top;
        public float right;
        public float bottom;

        public Detection(
                float score,
                float left,
                float top,
                float right,
                float bottom) {

            this.score = score;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }
    }

    private static class Anchor {
        float x;
        float y;

        Anchor(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    private List<Anchor> generateAnchors() {

        List<Anchor> result = new ArrayList<>();

        int[] strides = {8, 16, 16, 16};

        for (int stride : strides) {

            int featureSize =
                    (int) Math.ceil((double) SIZE / stride);

            for (int y = 0; y < featureSize; y++) {

                for (int x = 0; x < featureSize; x++) {

                    float centerX =
                            (x + 0.5f) * stride / SIZE;

                    float centerY =
                            (y + 0.5f) * stride / SIZE;

                    // Two anchors for each location
                    result.add(new Anchor(centerX, centerY));
                    result.add(new Anchor(centerX, centerY));
                }
            }
        }

        return result;
    }

    private float[][][][] prepareImage(Bitmap bitmap) {

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        float scale = Math.min(
                (float) SIZE / width,
                (float) SIZE / height);

        int resizedWidth = Math.round(width * scale);
        int resizedHeight = Math.round(height * scale);

        int offsetX = (SIZE - resizedWidth) / 2;
        int offsetY = (SIZE - resizedHeight) / 2;

        Bitmap resized = Bitmap.createScaledBitmap(
                bitmap,
                resizedWidth,
                resizedHeight,
                true);

        float[][][][] input =
                new float[1][SIZE][SIZE][3];

        for (int y = 0; y < resizedHeight; y++) {

            for (int x = 0; x < resizedWidth; x++) {

                int pixel = resized.getPixel(x, y);

                int targetY = y + offsetY;
                int targetX = x + offsetX;

                input[0][targetY][targetX][0] =
                        Color.red(pixel) / 255.0f;

                input[0][targetY][targetX][1] =
                        Color.green(pixel) / 255.0f;

                input[0][targetY][targetX][2] =
                        Color.blue(pixel) / 255.0f;
            }
        }

        if (resized != bitmap) {
            resized.recycle();
        }

        return input;
    }

    public Detection detect(Bitmap bitmap) {

        if (bitmap == null) {
            return null;
        }

        float[][][][] input = prepareImage(bitmap);

        float[][][] boxOutput =
                new float[1][ANCHOR_COUNT][18];

        float[][][] scoreOutput =
                new float[1][ANCHOR_COUNT][1];

        java.util.Map<Integer, Object> outputs =
                new java.util.HashMap<>();

        outputs.put(0, boxOutput);
        outputs.put(1, scoreOutput);

        detector.runForMultipleInputsOutputs(
                new Object[]{input},
                outputs);

        int bestIndex = -1;
        float bestScore = SCORE_THRESHOLD;

        for (int i = 0; i < ANCHOR_COUNT; i++) {

            float rawScore = scoreOutput[0][i][0];

            float score = (float) (
                    1.0 / (1.0 + Math.exp(-rawScore)));

            if (score > bestScore) {
                bestScore = score;
                bestIndex = i;
            }
        }

        if (bestIndex < 0) {
            return null;
        }

        return decodeDetection(
                boxOutput[0][bestIndex],
                anchors.get(bestIndex),
                bestScore,
                bitmap.getWidth(),
                bitmap.getHeight());
    }

    private Detection decodeDetection(
            float[] values,
            Anchor anchor,
            float score,
            int imageWidth,
            int imageHeight) {

        // MediaPipe reverse_output_order = true
        float centerX =
                values[1] / SIZE + anchor.x;

        float centerY =
                values[0] / SIZE + anchor.y;

        float boxWidth = values[3] / SIZE;
        float boxHeight = values[2] / SIZE;

        float left = centerX - boxWidth / 2f;
        float right = centerX + boxWidth / 2f;

        float top = centerY - boxHeight / 2f;
        float bottom = centerY + boxHeight / 2f;

        return new Detection(
                score,
                clamp(left),
                clamp(top),
                clamp(right),
                clamp(bottom));
    }

    private float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    public int getAnchorCount() {
        return anchors.size();
    }
}
