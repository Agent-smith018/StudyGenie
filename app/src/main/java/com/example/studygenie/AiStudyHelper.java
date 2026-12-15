package com.example.studygenie;

import android.content.Context;

import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * US-29: Talks to Gemini (free tier, through Firebase AI Logic).
 * 1. generateTopics: splits a course into 5-6 topics.
 * 2. generateQuiz: summary + 5 practical questions about ONE topic,
 *    avoiding questions the student has already seen.
 */
public final class AiStudyHelper {

    // If Firebase says this model isn't available, use the model name shown
    // in Firebase console -> AI Logic.
    private static final String MODEL_NAME = "gemini-3.5-flash";

    private static boolean appCheckReady = false;

    // A different angle each time, so quizzes don't repeat
    private static final String[] FOCUS_AREAS = {
            "the core basics, explained with everyday examples",
            "real-world situations where this topic is used",
            "common beginner mistakes and how to avoid them",
            "step-by-step problem solving",
            "comparing related ideas and choosing the right one",
            "practical tips a student can apply right away"
    };
    private static final Random random = new Random();

    public interface TopicsCallback {
        void onSuccess(List<String> topics);
        void onError(String message);
    }

    public interface QuizCallback {
        void onSuccess(String summary, List<QuizQuestion> questions);
        void onError(String message);
    }

    // Internal: what to do with the AI's JSON answer
    private interface JsonHandler {
        void handle(JSONObject json) throws Exception;
    }

    private AiStudyHelper() {
    }

    /**
     * Firebase AI Logic requires App Check. The debug provider lets the emulator
     * pass App Check after you register its debug token in the Firebase console.
     */
    private static void setUpAppCheck() {
        if (!appCheckReady) {
            FirebaseAppCheck.getInstance()
                    .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance());
            appCheckReady = true;
        }
    }

    // ---------- 1. Topics ----------

    public static void generateTopics(Context context, Course course, TopicsCallback callback) {
        String prompt = courseInfo(course)
                + "Split this course into 5 or 6 study topics that a student should learn, "
                + "in a sensible learning order. Each topic name must be short (2 to 5 words).\n\n"
                + "Reply with ONLY valid JSON, no markdown, in this exact format:\n"
                + "{\"topics\": [\"...\", \"...\", \"...\", \"...\", \"...\"]}";

        ask(context, prompt, json -> {
            JSONArray topicsJson = json.getJSONArray("topics");
            List<String> topics = new ArrayList<>();
            for (int i = 0; i < topicsJson.length(); i++) {
                String topic = topicsJson.getString(i).trim();
                if (!topic.isEmpty()) {
                    topics.add(topic);
                }
            }
            if (topics.isEmpty()) {
                callback.onError("The AI didn't create any topics. Please try again.");
            } else {
                callback.onSuccess(topics);
            }
        }, callback::onError);
    }

    // ---------- 2. Quiz for one topic ----------

    /**
     * @param previousQuestions questions this student already saw on this topic (can be empty)
     */
    public static void generateQuiz(Context context, Course course, String topic,
                                    List<String> previousQuestions, QuizCallback callback) {
        String focus = FOCUS_AREAS[random.nextInt(FOCUS_AREAS.length)];

        StringBuilder prompt = new StringBuilder(courseInfo(course));
        prompt.append("Topic to study: ").append(topic).append("\n")
                .append("Only cover this topic. This time, focus on: ").append(focus).append(".\n\n")
                .append("1. Write a clear study summary of this topic (120 to 180 words), ")
                .append("suitable for the given level. Use at least one concrete example.\n")
                .append("2. Write exactly 5 multiple-choice questions about this topic, each with ")
                .append("exactly 4 options and one correct answer. Make them PRACTICAL, not just definitions:\n")
                .append("   - at least 2 scenario questions (\"A student/developer wants to... what should they do?\")\n")
                .append("   - at least 1 \"what happens if...\" or \"what is the output/result...\" question ")
                .append("(use a short code snippet or a small calculation if the topic is technical)\n")
                .append("   - at least 1 question about spotting or fixing a mistake\n")
                .append("   - at most 1 pure definition question\n")
                .append("   Make the wrong options believable, and vary the position of the correct answer.\n");

        if (previousQuestions != null && !previousQuestions.isEmpty()) {
            prompt.append("\nThe student already saw these questions. Do NOT repeat them ")
                    .append("or ask the same thing in other words:\n");
            for (String q : previousQuestions) {
                prompt.append("- ").append(q).append("\n");
            }
        }

        prompt.append("\nReply with ONLY valid JSON, no markdown, in this exact format:\n")
                .append("{\"summary\": \"...\", \"questions\": [")
                .append("{\"question\": \"...\", \"options\": [\"...\", \"...\", \"...\", \"...\"], ")
                .append("\"answerIndex\": 0}]}\n")
                .append("answerIndex is the position (0 to 3) of the correct option.");

        ask(context, prompt.toString(), json -> {
            String summary = json.getString("summary");
            JSONArray questionsJson = json.getJSONArray("questions");

            List<QuizQuestion> questions = new ArrayList<>();
            for (int i = 0; i < questionsJson.length(); i++) {
                JSONObject q = questionsJson.getJSONObject(i);
                JSONArray optionsJson = q.getJSONArray("options");

                List<String> options = new ArrayList<>();
                for (int j = 0; j < optionsJson.length(); j++) {
                    options.add(optionsJson.getString(j));
                }

                int answer = q.getInt("answerIndex");
                if (options.size() >= 2 && answer >= 0 && answer < options.size()) {
                    questions.add(new QuizQuestion(q.getString("question"), options, answer));
                }
            }

            if (questions.isEmpty()) {
                callback.onError("The AI didn't create any questions. Please try again.");
            } else {
                callback.onSuccess(summary, questions);
            }
        }, callback::onError);
    }

    // ---------- Shared ----------

    private static String courseInfo(Course course) {
        return "You are a helpful study assistant for students.\n"
                + "Course title: " + course.getTitle() + "\n"
                + "Category: " + course.getCategory() + "\n"
                + "Level: " + course.getLevel() + "\n"
                + "Description: " + course.getDescription() + "\n\n";
    }

    /** Sends a prompt to Gemini and hands the JSON answer to the handler (on the main thread). */
    private static void ask(Context context, String promptText, JsonHandler handler,
                            java.util.function.Consumer<String> onError) {
        setUpAppCheck();

        GenerativeModel ai = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                .generativeModel(MODEL_NAME);
        GenerativeModelFutures model = GenerativeModelFutures.from(ai);

        Content prompt = new Content.Builder().addText(promptText).build();
        ListenableFuture<GenerateContentResponse> response = model.generateContent(prompt);

        Futures.addCallback(response, new FutureCallback<GenerateContentResponse>() {
            @Override
            public void onSuccess(GenerateContentResponse result) {
                try {
                    String text = result.getText();
                    // Keep only the JSON part, in case the AI wrapped it in ```json ... ```
                    int start = text == null ? -1 : text.indexOf('{');
                    int end = text == null ? -1 : text.lastIndexOf('}');
                    if (start < 0 || end <= start) {
                        onError.accept("The AI answer could not be read. Please try again.");
                        return;
                    }
                    handler.handle(new JSONObject(text.substring(start, end + 1)));
                } catch (Exception e) {
                    onError.accept("The AI answer could not be read. Please try again.");
                }
            }

            @Override
            public void onFailure(Throwable t) {
                String message = t.getMessage() != null ? t.getMessage() : "";
                if (message.contains("429") || message.toLowerCase().contains("quota")) {
                    onError.accept("The AI is busy right now. Please try again in a minute.");
                } else {
                    onError.accept("Could not reach the AI: " + message);
                }
            }
        }, ContextCompat.getMainExecutor(context)); // results come back on the main thread
    }
}