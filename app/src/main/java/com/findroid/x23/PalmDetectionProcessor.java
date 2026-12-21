
package com.findroid.x23;

import android.graphics.Bitmap;
import android.graphics.Color;

import org.tensorflow.lite.Interpreter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PalmDetectionProcessor {

    private static final int SIZE = 192;
    private static final int ANCHOR_COUNT = 2016;
    private static final float SCORE_THRESHOLD = 0.5f;
    private static final float NMS_THRESHOLD = 0.3f;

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

    private static class Letterbox {

        float[][][][] input;

        int resizedWidth;
        int resizedHeight;

        int offsetX;
        int offsetY;
    }

    // Generate the 2016 MediaPipe palm detector anchors.
    private List<Anchor> generateAnchors() {

        List<Anchor> result = new ArrayList<>();

        int[] strides = {8, 16, 16, 16};

        int layer = 0;

        while (layer < strides.length) {

            int lastLayer = layer;

            while (lastLayer < strides.length
                    && strides[lastLayer] == strides[layer]) {

                lastLayer++;
            }

            int stride = strides[layer];

            int featureSize =
                    (int) Math.ceil(
                            (double) SIZE / stride);

            int anchorsPerLocation =
                    2 * (lastLayer - layer);

            for (int y = 0; y < featureSize; y++) {

                for (int x = 0; x < featureSize; x++) {

                    float centerX =
                            (x + 0.5f) * stride / SIZE;

                    float centerY =
                            (y + 0.5f) * stride / SIZE;

                    for (int a = 0;
                         a < anchorsPerLocation; a++) {

                        result.add(
                                new Anchor(centerX, centerY));
                    }
                }
            }

            layer = lastLayer;
        }

        return result;
    }

    // Resize image while preserving its aspect ratio.
    private Letterbox prepareImage(Bitmap bitmap) {

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        float scale = Math.min(
                (float) SIZE / width,
                (float) SIZE / height);

        int resizedWidth =
                Math.round(width * scale);

        int resizedHeight =
                Math.round(height * scale);

        int offsetX =
                (SIZE - resizedWidth) / 2;

        int offsetY =
                (SIZE - resizedHeight) / 2;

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

                int targetX = x + offsetX;
                int targetY = y + offsetY;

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

        Letterbox result = new Letterbox();

        result.input = input;

        result.resizedWidth = resizedWidth;
        result.resizedHeight = resizedHeight;

        result.offsetX = offsetX;
        result.offsetY = offsetY;

        return result;
    }

    // Return the highest-confidence palm detection.
    public Detection detect(Bitmap bitmap) {

        List<Detection> results = detectAll(bitmap);

        if (results.isEmpty()) {
            return null;
        }

        return results.get(0);
    }

    // Detect all palms and remove overlapping detections.
    public List<Detection> detectAll(Bitmap bitmap) {

        List<Detection> results = new ArrayList<>();

        if (bitmap == null
                || bitmap.isRecycled()
                || bitmap.getWidth() <= 0
                || bitmap.getHeight() <= 0) {

            return results;
        }

        Letterbox prepared = prepareImage(bitmap);

        float[][][] boxOutput =
                new float[1][ANCHOR_COUNT][18];

        float[][][] scoreOutput =
                new float[1][ANCHOR_COUNT][1];

        Map<Integer, Object> outputs =
                new HashMap<>();

        outputs.put(0, boxOutput);
        outputs.put(1, scoreOutput);

        detector.runForMultipleInputsOutputs(
                new Object[]{prepared.input},
                outputs);

        for (int i = 0; i < ANCHOR_COUNT; i++) {

            float rawScore = scoreOutput[0][i][0];

            float score = sigmoid(rawScore);

            if (score < SCORE_THRESHOLD) {
                continue;
            }

            Detection detection = decodeDetection(
                    boxOutput[0][i],
                    anchors.get(i),
                    score,
                    prepared);

            if (detection != null) {
                results.add(detection);
            }
        }

        return applyNms(results);
    }

    private float sigmoid(float value) {

        if (value >= 0) {
            return (float) (
                    1.0 / (1.0 + Math.exp(-value)));
        }

        double exp = Math.exp(value);

        return (float) (exp / (1.0 + exp));
    }

    // Decode MediaPipe bounding box coordinates.
    private Detection decodeDetection(
            float[] values,
            Anchor anchor,
            float score,
            Letterbox prepared) {

        // reverse_output_order = true
        float centerX =
                values[0] / SIZE + anchor.x;

        float centerY =
                values[1] / SIZE + anchor.y;

        float boxWidth =
                values[2] / SIZE;

        float boxHeight =
                values[3] / SIZE;

        if (boxWidth <= 0 || boxHeight <= 0) {
            return null;
        }

        float left =
                centerX - boxWidth / 2f;

        float right =
                centerX + boxWidth / 2f;

        float top =
                centerY - boxHeight / 2f;

        float bottom =
                centerY + boxHeight / 2f;

        // Remove letterbox padding.
        left = (left * SIZE - prepared.offsetX)
                / prepared.resizedWidth;

        right = (right * SIZE - prepared.offsetX)
                / prepared.resizedWidth;

        top = (top * SIZE - prepared.offsetY)
                / prepared.resizedHeight;

        bottom = (bottom * SIZE - prepared.offsetY)
                / prepared.resizedHeight;

        left = clamp(left);
        right = clamp(right);
        top = clamp(top);
        bottom = clamp(bottom);

        if (right <= left || bottom <= top) {
            return null;
        }

        return new Detection(
                score,
                left,
                top,
                right,
                bottom);
    }

    // Non-maximum suppression.
    private List<Detection> applyNms(
            List<Detection> detections) {

        List<Detection> selected =
                new ArrayList<>();

        Collections.sort(
                detections,
                new Comparator<Detection>() {

                    @Override
                    public int compare(
                            Detection a,
                            Detection b) {

                        return Float.compare(
                                b.score,
                                a.score);
                    }
                });

        for (Detection candidate : detections) {

            boolean overlaps = false;

            for (Detection accepted : selected) {

                if (intersectionOverUnion(
                        candidate,
                        accepted) > NMS_THRESHOLD) {

                    overlaps = true;
                    break;
                }
            }

            if (!overlaps) {
                selected.add(candidate);
            }
        }

        return selected;
    }

    private float intersectionOverUnion(
            Detection a,
            Detection b) {

        float left = Math.max(a.left, b.left);
        float top = Math.max(a.top, b.top);

        float right = Math.min(a.right, b.right);
        float bottom = Math.min(a.bottom, b.bottom);

        float intersectionWidth =
                Math.max(0f, right - left);

        float intersectionHeight =
                Math.max(0f, bottom - top);

        float intersection =
                intersectionWidth * intersectionHeight;

        float areaA =
                (a.right - a.left)
                        * (a.bottom - a.top);

        float areaB =
                (b.right - b.left)
                        * (b.bottom - b.top);

        float union =
                areaA + areaB - intersection;

        if (union <= 0f) {
            return 0f;
        }

        return intersection / union;
    }

    private float clamp(float value) {

        return Math.max(
                0f,
                Math.min(1f, value));
    }

    public int getAnchorCount() {
        return anchors.size();
    }
}
