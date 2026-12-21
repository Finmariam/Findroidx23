
package com.findroid.x23;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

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
    private static final int HAND_SIZE = 224;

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

        public final float[] keypointX = new float[7];
        public final float[] keypointY = new float[7];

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

    /*
     * Stores the transformation used to create
     * the 224 x 224 hand image.
     */

    public static class HandCrop {

        public final Bitmap bitmap;

        public final float centerX;
        public final float centerY;

        public final float side;
        public final float rotation;
        public final float scale;

        public final int outputSize;

        public HandCrop(
                Bitmap bitmap,
                float centerX,
                float centerY,
                float side,
                float rotation,
                int outputSize) {

            this.bitmap = bitmap;
            this.centerX = centerX;
            this.centerY = centerY;
            this.side = side;
            this.rotation = rotation;
            this.outputSize = outputSize;
            this.scale = outputSize / side;
        }

        /*
         * Converts normalized crop coordinates
         * into normalized original-image coordinates.
         */

        public float[] toOriginalCoordinates(
                float x,
                float y,
                int imageWidth,
                int imageHeight) {

            if (imageWidth <= 0 || imageHeight <= 0
                    || scale <= 0f) {

                return new float[]{0f, 0f};
            }

            float cropX =
                    x * outputSize - outputSize / 2f;

            float cropY =
                    y * outputSize - outputSize / 2f;

            float localX = cropX / scale;
            float localY = cropY / scale;

            double radians = Math.toRadians(rotation);

            float originalX =
                    centerX
                    + (float) (
                        Math.cos(radians) * localX
                        + Math.sin(radians) * localY
                    );

            float originalY =
                    centerY
                    + (float) (
                        -Math.sin(radians) * localX
                        + Math.cos(radians) * localY
                    );

            return new float[]{
                    originalX / imageWidth,
                    originalY / imageHeight
            };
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

    private Letterbox prepareImage(Bitmap bitmap) {

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        float imageScale = Math.min(
                (float) SIZE / width,
                (float) SIZE / height);

        int resizedWidth =
                Math.round(width * imageScale);

        int resizedHeight =
                Math.round(height * imageScale);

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

        try {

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

        } finally {

            if (resized != bitmap
                    && !resized.isRecycled()) {

                resized.recycle();
            }
        }

        Letterbox result = new Letterbox();

        result.input = input;
        result.resizedWidth = resizedWidth;
        result.resizedHeight = resizedHeight;
        result.offsetX = offsetX;
        result.offsetY = offsetY;

        return result;
    }

    public Detection detect(Bitmap bitmap) {

        List<Detection> results = detectAll(bitmap);

        if (results.isEmpty()) {
            return null;
        }

        return results.get(0);
    }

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

        Map<Integer, Object> outputs = new HashMap<>();

        outputs.put(0, boxOutput);
        outputs.put(1, scoreOutput);

        detector.runForMultipleInputsOutputs(
                new Object[]{prepared.input},
                outputs);

        for (int i = 0; i < ANCHOR_COUNT; i++) {

            float score = sigmoid(
                    scoreOutput[0][i][0]);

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

        return (float) (
                exp / (1.0 + exp));
    }

    private Detection decodeDetection(
            float[] values,
            Anchor anchor,
            float score,
            Letterbox prepared) {

        if (values == null || values.length < 18) {
            return null;
        }

        float centerX =
                values[0] / SIZE + anchor.x;

        float centerY =
                values[1] / SIZE + anchor.y;

        float boxWidth =
                values[2] / SIZE;

        float boxHeight =
                values[3] / SIZE;

        if (!Float.isFinite(centerX)
                || !Float.isFinite(centerY)
                || !Float.isFinite(boxWidth)
                || !Float.isFinite(boxHeight)
                || boxWidth <= 0
                || boxHeight <= 0) {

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

        left = removePaddingX(left, prepared);
        right = removePaddingX(right, prepared);

        top = removePaddingY(top, prepared);
        bottom = removePaddingY(bottom, prepared);

        left = clamp(left);
        right = clamp(right);
        top = clamp(top);
        bottom = clamp(bottom);

        if (right <= left || bottom <= top) {
            return null;
        }

        Detection detection = new Detection(
                score,
                left,
                top,
                right,
                bottom);

        for (int i = 0; i < 7; i++) {

            int offset = 4 + i * 2;

            float keyX =
                    values[offset] / SIZE + anchor.x;

            float keyY =
                    values[offset + 1] / SIZE + anchor.y;

            detection.keypointX[i] =
                    clamp(removePaddingX(keyX, prepared));

            detection.keypointY[i] =
                    clamp(removePaddingY(keyY, prepared));
        }

        return detection;
    }

    private float removePaddingX(
            float value,
            Letterbox prepared) {

        return (value * SIZE - prepared.offsetX)
                / prepared.resizedWidth;
    }

    private float removePaddingY(
            float value,
            Letterbox prepared) {

        return (value * SIZE - prepared.offsetY)
                / prepared.resizedHeight;
    }

    /*
     * Original crop method.
     * Kept for compatibility with existing code.
     */

    public Bitmap createHandCrop(
            Bitmap source,
            Detection detection) {

        HandCrop result =
                createHandCropWithTransform(source, detection);

        return result == null ? null : result.bitmap;
    }

    /*
     * Creates a rotated hand crop and stores
     * the transformation required to reverse it.
     */

    public HandCrop createHandCropWithTransform(
            Bitmap source,
            Detection detection) {

        if (source == null
                || source.isRecycled()
                || detection == null) {

            return null;
        }

        int sourceWidth = source.getWidth();
        int sourceHeight = source.getHeight();

        float boxWidth =
                (detection.right - detection.left)
                        * sourceWidth;

        float boxHeight =
                (detection.bottom - detection.top)
                        * sourceHeight;

        if (boxWidth <= 1f || boxHeight <= 1f) {
            return null;
        }

        float centerX =
                (detection.left + detection.right)
                        * 0.5f * sourceWidth;

        float centerY =
                (detection.top + detection.bottom)
                        * 0.5f * sourceHeight;

        float wristX =
                detection.keypointX[0] * sourceWidth;

        float wristY =
                detection.keypointY[0] * sourceHeight;

        float middleX =
                detection.keypointX[2] * sourceWidth;

        float middleY =
                detection.keypointY[2] * sourceHeight;

        float dx = middleX - wristX;
        float dy = middleY - wristY;

        float rotation = 0f;

        if (Math.abs(dx) + Math.abs(dy) > 1f) {

            float angle = (float) Math.toDegrees(
                    Math.atan2(dy, dx));

            rotation = -90f - angle;
        }

        float side =
                Math.max(boxWidth, boxHeight) * 2.6f;

        if (side < 20f || !Float.isFinite(side)) {
            return null;
        }

        float halfShift = boxHeight * 0.5f;

        double radians = Math.toRadians(rotation);

        centerX +=
                (float) (Math.sin(radians) * halfShift);

        centerY -=
                (float) (Math.cos(radians) * halfShift);

        Bitmap output = Bitmap.createBitmap(
                HAND_SIZE,
                HAND_SIZE,
                Bitmap.Config.ARGB_8888);

        try {

            Canvas canvas = new Canvas(output);

            canvas.drawColor(Color.BLACK);

            Paint paint = new Paint(
                    Paint.FILTER_BITMAP_FLAG
                            | Paint.ANTI_ALIAS_FLAG);

            float imageScale = HAND_SIZE / side;

            canvas.translate(
                    HAND_SIZE / 2f,
                    HAND_SIZE / 2f);

            canvas.scale(imageScale, imageScale);

            canvas.rotate(rotation);

            canvas.translate(-centerX, -centerY);

            canvas.drawBitmap(
                    source,
                    0f,
                    0f,
                    paint);

            return new HandCrop(
                    output,
                    centerX,
                    centerY,
                    side,
                    rotation,
                    HAND_SIZE);

        } catch (Exception e) {

            if (!output.isRecycled()) {
                output.recycle();
            }

            return null;
        }
    }

    private List<Detection> applyNms(
            List<Detection> detections) {

        List<Detection> selected =
                new ArrayList<>();

        List<Detection> remaining =
                new ArrayList<>(detections);

        Collections.sort(
                remaining,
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

        while (!remaining.isEmpty()) {

            Detection best = remaining.remove(0);

            List<Detection> cluster =
                    new ArrayList<>();

            cluster.add(best);

            for (int i = remaining.size() - 1;
                 i >= 0; i--) {

                Detection candidate = remaining.get(i);

                if (intersectionOverUnion(
                        best,
                        candidate) > NMS_THRESHOLD) {

                    cluster.add(candidate);
                    remaining.remove(i);
                }
            }

            selected.add(mergeDetections(cluster));
        }

        return selected;
    }

    private Detection mergeDetections(
            List<Detection> cluster) {

        if (cluster.size() == 1) {
            return cluster.get(0);
        }

        float totalWeight = 0f;

        float left = 0f;
        float top = 0f;
        float right = 0f;
        float bottom = 0f;

        float[] keyX = new float[7];
        float[] keyY = new float[7];

        float highestScore = 0f;

        for (Detection detection : cluster) {

            float weight =
                    Math.max(detection.score, 0.0001f);

            totalWeight += weight;

            left += detection.left * weight;
            top += detection.top * weight;
            right += detection.right * weight;
            bottom += detection.bottom * weight;

            for (int i = 0; i < 7; i++) {

                keyX[i] += detection.keypointX[i] * weight;
                keyY[i] += detection.keypointY[i] * weight;
            }

            highestScore =
                    Math.max(highestScore, detection.score);
        }

        Detection merged = new Detection(
                highestScore,
                left / totalWeight,
                top / totalWeight,
                right / totalWeight,
                bottom / totalWeight);

        for (int i = 0; i < 7; i++) {

            merged.keypointX[i] =
                    keyX[i] / totalWeight;

            merged.keypointY[i] =
                    keyY[i] / totalWeight;
        }

        return merged;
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
