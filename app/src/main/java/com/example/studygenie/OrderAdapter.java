package com.example.studygenie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Shows the student's orders.
 * US-19: each order also lists the courses bought in it; tapping a course opens it.
 */
public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.OrderViewHolder> {

    /** US-19: tap on a course inside an order. */
    public interface OnOrderCourseClickListener {
        void onOrderCourseClick(OrderItem item);
    }

    private final List<Order> orderList;
    private final OnOrderCourseClickListener listener;

    public OrderAdapter(List<Order> orderList, OnOrderCourseClickListener listener) {
        this.orderList = orderList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_order, parent, false);

        return new OrderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull OrderViewHolder holder,
            int position
    ) {
        Order order = orderList.get(position);

        // US-19: short readable number instead of the long Stripe id
        holder.tvOrderId.setText("Order " + order.getShortNumber());

        if (order.getCreatedAt() != null) {

            SimpleDateFormat dateFormat =
                    new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.CANADA);

            holder.tvOrderDate.setText(dateFormat.format(new Date(order.getCreatedAt())));

        } else {
            holder.tvOrderDate.setText("Date unavailable");
        }

        String currency = order.getCurrency() != null
                ? order.getCurrency()
                : "CAD";

        holder.tvOrderTotal.setText(
                String.format(
                        Locale.CANADA,
                        "%s $%.2f",
                        currency,
                        order.getTotalCad()
                )
        );

        String status = order.getStatus() != null
                ? order.getStatus().toUpperCase(Locale.ROOT)
                : "UNKNOWN";

        holder.tvOrderStatus.setText(status);

        bindItems(holder, order.getItemList());
    }

    // US-19: one row per purchased course
    private void bindItems(OrderViewHolder holder, List<OrderItem> items) {
        holder.layoutItems.removeAllViews();

        holder.tvItemCount.setText(items.isEmpty()
                ? "Course details not available"
                : items.size() + (items.size() == 1 ? " course" : " courses"));

        LayoutInflater inflater = LayoutInflater.from(holder.itemView.getContext());
        for (OrderItem item : items) {
            View row = inflater.inflate(R.layout.item_order_course, holder.layoutItems, false);

            TextView txtTitle = row.findViewById(R.id.txtOrderCourseTitle);
            TextView txtTeacher = row.findViewById(R.id.txtOrderCourseTeacher);
            TextView txtPrice = row.findViewById(R.id.txtOrderCoursePrice);

            txtTitle.setText(item.getTitle() != null && !item.getTitle().isEmpty()
                    ? item.getTitle() : "Course");
            if (item.getTeacherName() != null && !item.getTeacherName().isEmpty()) {
                txtTeacher.setVisibility(View.VISIBLE);
                txtTeacher.setText("by " + item.getTeacherName());
            } else {
                txtTeacher.setVisibility(View.GONE);
            }
            txtPrice.setText(item.getPriceCad() == 0
                    ? "Free"
                    : String.format(Locale.CANADA, "$%.2f", item.getPriceCad()));

            row.setOnClickListener(v -> {
                if (listener != null && item.getCourseId() != null) {
                    listener.onOrderCourseClick(item);
                }
            });

            holder.layoutItems.addView(row);
        }
    }

    @Override
    public int getItemCount() {
        return orderList.size();
    }

    static class OrderViewHolder extends RecyclerView.ViewHolder {

        TextView tvOrderId;
        TextView tvOrderDate;
        TextView tvOrderTotal;
        TextView tvOrderStatus;
        TextView tvItemCount;      // US-19
        LinearLayout layoutItems;  // US-19

        public OrderViewHolder(@NonNull View itemView) {
            super(itemView);

            tvOrderId = itemView.findViewById(R.id.tvOrderId);
            tvOrderDate = itemView.findViewById(R.id.tvOrderDate);
            tvOrderTotal = itemView.findViewById(R.id.tvOrderTotal);
            tvOrderStatus = itemView.findViewById(R.id.tvOrderStatus);
            tvItemCount = itemView.findViewById(R.id.tvOrderItemCount);
            layoutItems = itemView.findViewById(R.id.layoutOrderItems);
        }
    }
}