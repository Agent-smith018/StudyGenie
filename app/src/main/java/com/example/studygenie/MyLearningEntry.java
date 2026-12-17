package com.example.studygenie;

/**
 * US-21: One purchased course in "My Learning": the course + when it was bought.
 */
public class MyLearningEntry {

    private final Course course;
    private final long enrolledAt; // 0 if unknown (older enrollments saved as "true")

    public MyLearningEntry(Course course, long enrolledAt) {
        this.course = course;
        this.enrolledAt = enrolledAt;
    }

    public Course getCourse() { return course; }
    public long getEnrolledAt() { return enrolledAt; }
}