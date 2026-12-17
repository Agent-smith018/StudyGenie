package com.example.studygenie;

/**
 * US-19: One course inside an order.
 * Saved by the backend in orders/<uid>/<orderId>/items/<courseId>.
 */
public class OrderItem {

    private String courseId;
    private String title;
    private String teacherId;
    private String teacherName;
    private double priceCad;

    // Firebase requires an empty constructor to deserialize data.
    public OrderItem() {
    }

    public String getCourseId() { return courseId; }
    public void setCourseId(String courseId) { this.courseId = courseId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getTeacherId() { return teacherId; }
    public void setTeacherId(String teacherId) { this.teacherId = teacherId; }

    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    public double getPriceCad() { return priceCad; }
    public void setPriceCad(double priceCad) { this.priceCad = priceCad; }
}