package com.example.studygenie;

import com.google.firebase.database.Exclude;

/**
 * US-08: One course in Firebase at courses/<courseId>.
 * Field names match what Smit's CreateCourseActivity (US-07) saves.
 */
public class Course {

    /** Intent key for passing a course id to another screen (Edit in US-09). */
    public static final String EXTRA_COURSE_ID = "courseId";

    private String courseId;     // the Firebase key, not stored inside the course
    private String teacherId;
    private String teacherName;
    private String title;
    private String description;
    private String category;
    private String level;
    private double priceCad;
    private String contentUrl;
    private Long createdAt;

    // Firebase needs an empty constructor
    public Course() {
    }

    @Exclude
    public String getCourseId() { return courseId; }

    @Exclude
    public void setCourseId(String courseId) { this.courseId = courseId; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public double getPriceCad() { return priceCad; }
    public void setPriceCad(double priceCad) { this.priceCad = priceCad; }

    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }

    public Long getCreatedAt() { return createdAt; }
    public void setCreatedAt(Long createdAt) { this.createdAt = createdAt; }
}