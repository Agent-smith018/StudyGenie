package com.example.studygenie;

import com.google.firebase.database.Exclude;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Represents one completed student order stored in Firebase.
// US-19: also holds the purchased courses (items).
public class Order {

    private String orderId;
    private String paymentIntentId;
    private double totalCad;
    private String currency;
    private String status;
    private Long createdAt;

    // US-19: courseId -> course bought in this order
    private Map<String, OrderItem> items = new HashMap<>();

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

    public Map<String, OrderItem> getItems() {
        return items;
    }

    public void setItems(Map<String, OrderItem> items) {
        this.items = items != null ? items : new HashMap<>();
    }

    /** US-19: the courses as a list, sorted by title. */
    @Exclude
    public List<OrderItem> getItemList() {
        List<OrderItem> list = new ArrayList<>();
        for (Map.Entry<String, OrderItem> entry : items.entrySet()) {
            OrderItem item = entry.getValue();
            if (item != null) {
                if (item.getCourseId() == null) {
                    item.setCourseId(entry.getKey());
                }
                list.add(item);
            }
        }
        list.sort((a, b) -> String.valueOf(a.getTitle())
                .compareToIgnoreCase(String.valueOf(b.getTitle())));
        return list;
    }

    /**
     * US-19: short, readable order number, e.g. "#3F9K2A7Q".
     * The real id is the Stripe PaymentIntent id (pi_...), too long to show.
     */
    @Exclude
    public String getShortNumber() {
        String id = orderId != null ? orderId : "";
        String tail = id.length() > 8 ? id.substring(id.length() - 8) : id;
        return "#" + tail.toUpperCase(java.util.Locale.ROOT);
    }
}