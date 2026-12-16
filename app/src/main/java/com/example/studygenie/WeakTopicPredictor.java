package com.example.studygenie;

import android.content.Context;
import android.util.Log;

import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * US-30: Runs the weak-topic model (trained in Colab on ASSISTments 2012-13)
 * on the phone with LiteRT (TensorFlow Lite).
 *
 * Input: the same 4 numbers used in training
 *   attempts, correct_rate, recent_rate, days_since
 * Output: chance (0 to 1) the student answers the next question on the topic correctly.
 * Below WEAK_THRESHOLD = weak topic.
 */
public final class WeakTopicPredictor {

    private static final String TAG = "WeakTopicPredictor";
    private static final String MODEL_FILE = "weak_topic_model.tflite";

    // Same values as in the Colab notebook
    public static final float WEAK_THRESHOLD = 0.65f;
    private static final float ATTEMPTS_CAP = 100f;
    private static final float DAYS_CAP = 60f;

    private final Interpreter interpreter;

    public WeakTopicPredictor(Context context) throws IOException {
        interpreter = new Interpreter(loadModel(context));
    }

    /** Reads the .tflite file from app/src/main/assets into memory. */
    private static ByteBuffer loadModel(Context context) throws IOException {
        try (InputStream in = context.getAssets().open(MODEL_FILE)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = in.read(chunk)) != -1) {
                bytes.write(chunk, 0, read);
            }
            byte[] model = bytes.toByteArray();

            ByteBuffer buffer = ByteBuffer.allocateDirect(model.length).order(ByteOrder.nativeOrder());
            buffer.put(model);
            buffer.rewind();
            return buffer;
        }
    }

    /** Chance (0 to 1) of answering the next question correctly. */
    public float predict(float attempts, float correctRate, float recentRate, float daysSince) {
        float[][] input = {{
                Math.min(attempts, ATTEMPTS_CAP),
                correctRate,
                recentRate,
                Math.max(0f, Math.min(daysSince, DAYS_CAP))
        }};
        float[][] output = new float[1][1];
        interpreter.run(input, output);
        return output[0][0];
    }

    /** Uses a student's record on one topic. */
    /** Uses a student's record on one topic. */
    public float predict(TopicStats topic) {
        return predict(
                topic.getQuestionsAnswered(),          // attempts (counted answers)
                (float) topic.getCorrectRate(),        // correct_rate
                (float) topic.getRecentRate(),         // recent_rate (last 5 answers, like in Colab)
                topic.getDaysSincePractice());         // days_since
    }

    public static boolean isWeak(float probability) {
        return probability < WEAK_THRESHOLD;
    }

    /**
     * Prints the 5 example students from the notebook to Logcat (tag "WeakTopicPredictor").
     * They must match Colab: 0.442, 0.606, 0.799, 0.884, 0.607.
     */
    public void logSelfTest() {
        float[][] examples = {
                {5, 0.2f, 0.2f, 1},
                {10, 0.5f, 0.4f, 3},
                {10, 0.8f, 0.8f, 1},
                {25, 0.9f, 1.0f, 0},
                {15, 0.7f, 0.6f, 30},
        };
        for (float[] e : examples) {
            float p = predict(e[0], e[1], e[2], e[3]);
            Log.d(TAG, String.format(java.util.Locale.US,
                    "attempts=%.0f correct=%.1f recent=%.1f days=%.0f -> %.3f %s",
                    e[0], e[1], e[2], e[3], p, isWeak(p) ? "WEAK" : "STRONG"));
        }
    }

    public void close() {
        interpreter.close();
    }
}