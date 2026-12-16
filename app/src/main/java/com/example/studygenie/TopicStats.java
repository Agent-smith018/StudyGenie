package com.example.studygenie;

import java.util.ArrayList;
import java.util.List;

/**
 * US-29: A student's record for one topic, built from quizHistory.
 * US-30: Only answers that still count are kept (accepted reports are removed),
 * and the ML model turns these numbers into a level.
 */
public class TopicStats {

    public enum Level { NOT_STARTED, NOT_ENOUGH_DATA, NEEDS_PRACTICE, GETTING_THERE, MASTERED }

    /** Don't judge a topic from one quiz: it could be bad luck. */
    public static final int MIN_QUIZZES_FOR_LEVEL = 2;
    public static final float MASTERED_FROM = 0.80f;
    private static final int RECENT_ANSWERS = 5; // same as recent_rate in the Colab training

    private final int index;
    private final String name;

    private int quizzes = 0;                                // quizzes taken on this topic
    private final List<Boolean> answers = new ArrayList<>(); // counted answers, oldest first (true = correct)
    private long lastTakenAt = 0;                            // time of the most recent quiz

    // ML prediction (chance of a correct next answer), null until there is enough data
    private Float prediction = null;

    public TopicStats(int index, String name) {
        this.index = index;
        this.name = name;
    }

    /** One quiz: its counted answers in question order (reported questions already removed). */
    public void addAttempt(List<Boolean> countedAnswers, long takenAt) {
        quizzes++;
        answers.addAll(countedAnswers);
        lastTakenAt = Math.max(lastTakenAt, takenAt);
    }

    public int getIndex() { return index; }
    public String getName() { return name; }
    public int getQuizzes() { return quizzes; }
    public boolean isPractised() { return quizzes > 0; }
    public boolean hasEnoughData() { return quizzes >= MIN_QUIZZES_FOR_LEVEL && !answers.isEmpty(); }

    /** Counted questions answered (model input "attempts"). */
    public int getQuestionsAnswered() { return answers.size(); }

    /** Overall correct rate (model input "correct_rate"). */
    public double getCorrectRate() {
        return rate(0);
    }

    /** Correct rate of the last 5 answers (model input "recent_rate"). */
    public double getRecentRate() {
        return rate(Math.max(0, answers.size() - RECENT_ANSWERS));
    }

    private double rate(int from) {
        int total = answers.size() - from;
        if (total <= 0) {
            return 0;
        }
        int correct = 0;
        for (int i = from; i < answers.size(); i++) {
            if (answers.get(i)) {
                correct++;
            }
        }
        return (double) correct / total;
    }

    /** Whole days since the last quiz on this topic (model input "days_since"). */
    public int getDaysSincePractice() {
        if (lastTakenAt == 0) {
            return 0;
        }
        long millis = System.currentTimeMillis() - lastTakenAt;
        return (int) Math.max(0, millis / (24L * 60 * 60 * 1000));
    }

    public Float getPrediction() { return prediction; }
    public void setPrediction(Float prediction) { this.prediction = prediction; }

    public Level getLevel() {
        if (!isPractised()) {
            return Level.NOT_STARTED;
        }
        if (!hasEnoughData() || prediction == null) {
            return Level.NOT_ENOUGH_DATA;
        }
        if (WeakTopicPredictor.isWeak(prediction)) {
            return Level.NEEDS_PRACTICE;
        }
        if (prediction < MASTERED_FROM) {
            return Level.GETTING_THERE;
        }
        return Level.MASTERED;
    }

    public boolean needsPractice() {
        return getLevel() == Level.NEEDS_PRACTICE;
    }
}