

package com.example.studygenie;

import com.google.firebase.database.Exclude;

/**
 * US-15: One course in a student's cart, saved at carts/<uid>/<courseId>.
 */
public class CartItem {

    private String courseId;   // the Firebase key, not stored inside the item
    private String title;
    private String teacherName;
    private double priceCad;
    private Long addedAt;

    // Firebase needs an empty constructor
    public CartItem() {
    }

    public CartItem(Course course) {
        this.courseId = course.getCourseId();
        this.title = course.getTitle();
        this.teacherName = course.getTeacherName();
        this.priceCad = course.getPriceCad();
    }

    @Exclude
    public String getCourseId() { return courseId; }

    @Exclude
    public void setCourseId(String courseId) { this.courseId = courseId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    public double getPriceCad() { return priceCad; }
    public void setPriceCad(double priceCad) { this.priceCad = priceCad; }

    public Long getAddedAt() { return addedAt; }
    public void setAddedAt(Long addedAt) { this.addedAt = addedAt; }
}