
package com.example.studygenie;

// Represents one completed student order stored in Firebase.
public class Order {

    private String orderId;
    private String paymentIntentId;
    private double totalCad;
    private String currency;
    private String status;
    private Long createdAt;

    // Firebase requires an empty constructor to deserialize data.
    public Order() {
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getPaymentIntentId() {
        return paymentIntentId;
    }

    public void setPaymentIntentId(String paymentIntentId) {
        this.paymentIntentId = paymentIntentId;
    }

    public double getTotalCad() {
        return totalCad;
    }

    public void setTotalCad(double totalCad) {
        this.totalCad = totalCad;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Long createdAt) {
        this.createdAt = createdAt;
    }
}
