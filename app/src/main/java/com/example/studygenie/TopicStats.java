package com.example.studygenie;

/**
 * US-29: A student's record for one topic, built from quizHistory.
 * US-30 (ML) uses these numbers to predict Strong / Weak.
 */
public class TopicStats {

    private final int index;
    private final String name;

    private int quizzes = 0;            // how many quizzes on this topic
    private int questionsAnswered = 0;  // total questions answered
    private int correctAnswers = 0;     // total correct answers
    private double lastQuizRate = 0;    // score of the most recent quiz (0 to 1)
    private long lastTakenAt = 0;       // time of the most recent quiz

    public TopicStats(int index, String name) {
        this.index = index;
        this.name = name;
    }

    public void addAttempt(int score, int total, long takenAt) {
        quizzes++;
        questionsAnswered += total;
        correctAnswers += score;
        if (takenAt >= lastTakenAt) {
            lastTakenAt = takenAt;
            lastQuizRate = total == 0 ? 0 : (double) score / total;
        }
    }

    public int getIndex() { return index; }
    public String getName() { return name; }
    public int getQuizzes() { return quizzes; }
    public int getQuestionsAnswered() { return questionsAnswered; }
    public boolean isPractised() { return quizzes > 0; }
    public double getLastQuizRate() { return lastQuizRate; }

    /** Overall correct rate on this topic (0 to 1). */
    public double getCorrectRate() {
        return questionsAnswered == 0 ? 0 : (double) correctAnswers / questionsAnswered;
    }

    /** Whole days since the last quiz on this topic. */
    public int getDaysSincePractice() {
        if (lastTakenAt == 0) {
            return 0;
        }
        long millis = System.currentTimeMillis() - lastTakenAt;
        return (int) Math.max(0, millis / (24L * 60 * 60 * 1000));
    }
}