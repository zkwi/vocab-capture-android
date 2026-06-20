package io.github.zkwi.vocabularycapture.ocr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.IOException;
import java.io.InputStream;

public class MlKitOcrEngine {
    public interface Callback {
        void onSuccess(String text);

        default void onSuccess(String text, int rotationDegrees) {
            onSuccess(text);
        }

        void onError(Exception exception);
    }

    private final TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    private static final int[] ROTATIONS = new int[]{0, 90, 180, 270};
    private static final int MAX_IMAGE_SIDE = 1800;
    private static final float ROTATION_MARGIN_RATIO = 0.18f;
    private static final int ROTATION_MARGIN_MIN = 1200;

    public void recognize(Context context, Uri uri, Callback callback) {
        try {
            Bitmap source = decodeBitmap(context, uri);
            if (source == null) {
                recognizeFromFilePath(context, uri, callback);
                return;
            }
            processRotation(context, source, 0, null, null, callback);
        } catch (Exception exception) {
            callback.onError(exception);
        }
    }

    private void recognizeFromFilePath(Context context, Uri uri, Callback callback) throws IOException {
        InputImage image = InputImage.fromFilePath(context, uri);
        recognizer.process(image)
                .addOnSuccessListener(result -> callback.onSuccess(result.getText(), 0))
                .addOnFailureListener(callback::onError);
    }

    private Bitmap decodeBitmap(Context context, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight);
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            return BitmapFactory.decodeStream(input, null, options);
        }
    }

    private int calculateInSampleSize(int width, int height) {
        int sampleSize = 1;
        int largestSide = Math.max(width, height);
        while (largestSide / sampleSize > MAX_IMAGE_SIDE) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    private void processRotation(Context context, Bitmap source, int index, Candidate best, Exception firstError, Callback callback) {
        if (index >= ROTATIONS.length) {
            if (best != null) {
                callback.onSuccess(best.text, best.rotationDegrees);
            } else if (firstError != null) {
                callback.onError(firstError);
            } else {
                callback.onSuccess("", 0);
            }
            return;
        }

        int rotation = ROTATIONS[index];
        Bitmap candidateBitmap = rotation == 0 ? source : rotateBitmap(source, rotation);
        if (candidateBitmap == null) {
            processRotation(context, source, index + 1, best, firstError, callback);
            return;
        }

        InputImage image = InputImage.fromBitmap(candidateBitmap, 0);
        recognizer.process(image)
                .addOnSuccessListener(result -> {
                    String text = result.getText() == null ? "" : result.getText().trim();
                    Candidate candidate = new Candidate(text, rotation, scoreText(text));
                    Candidate better = chooseBetterCandidate(best, candidate);
                    recycleIfNeeded(source, candidateBitmap);
                    processRotation(context, source, index + 1, better, firstError, callback);
                })
                .addOnFailureListener(exception -> {
                    recycleIfNeeded(source, candidateBitmap);
                    processRotation(context, source, index + 1, best, firstError == null ? exception : firstError, callback);
                });
    }

    private Candidate chooseBetterCandidate(Candidate best, Candidate candidate) {
        if (best == null) {
            return candidate;
        }

        if (best.rotationDegrees == 0 && candidate.rotationDegrees != 0) {
            int margin = Math.max(ROTATION_MARGIN_MIN, Math.round(best.score * ROTATION_MARGIN_RATIO));
            return candidate.score > best.score + margin ? candidate : best;
        }

        return candidate.score > best.score ? candidate : best;
    }

    private Bitmap rotateBitmap(Bitmap source, int rotation) {
        try {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private void recycleIfNeeded(Bitmap source, Bitmap candidate) {
        if (candidate != source && !candidate.isRecycled()) {
            candidate.recycle();
        }
    }

    private int scoreText(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }

        int letters = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i))) {
                letters++;
            }
        }

        int words = 0;
        String[] tokens = text.split("[^a-zA-Z]+");
        for (String token : tokens) {
            if (token.length() >= 3) {
                words++;
            }
        }

        int lines = text.split("\\n+").length;
        return words * 1000 + letters * 4 + lines * 20 + text.length();
    }

    private static class Candidate {
        final String text;
        final int rotationDegrees;
        final int score;

        Candidate(String text, int rotationDegrees, int score) {
            this.text = text;
            this.rotationDegrees = rotationDegrees;
            this.score = score;
        }
    }

    public void close() {
        recognizer.close();
    }
}
