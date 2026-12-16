
package com.example.studygenie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

// Displays the student's orders inside the Orders RecyclerView.
public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.OrderViewHolder> {

    private final List<Order> orderList;

    // Receive the list of orders retrieved from Firebase.
    public OrderAdapter(List<Order> orderList) {
        this.orderList = orderList;
    }

    // Connect each RecyclerView row to item_order.xml.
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

    // Display the information for the current order.
    @Override
    public void onBindViewHolder(
            @NonNull OrderViewHolder holder,
            int position
    ) {
        Order order = orderList.get(position);

        // Display a shortened order ID for readability.
        String orderId = order.getOrderId() != null
                ? order.getOrderId()
                : "Unknown";

        holder.tvOrderId.setText(
                "Order: " + orderId
        );

        // Convert the Firebase timestamp into a readable date.
        if (order.getCreatedAt() != null) {

            SimpleDateFormat dateFormat =
                    new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.CANADA);

            String formattedDate = dateFormat.format(
                    new Date(order.getCreatedAt())
            );

            holder.tvOrderDate.setText(formattedDate);

        } else {
            holder.tvOrderDate.setText("Date unavailable");
        }

        // Display the order total using its currency.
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

        // Display the order payment status.
        String status = order.getStatus() != null
                ? order.getStatus().toUpperCase(Locale.ROOT)
                : "UNKNOWN";

        holder.tvOrderStatus.setText(status);
    }

    // Return the number of orders in the list.
    @Override
    public int getItemCount() {
        return orderList.size();
    }

    // Holds references to the views inside each order card.
    static class OrderViewHolder extends RecyclerView.ViewHolder {

        TextView tvOrderId;
        TextView tvOrderDate;
        TextView tvOrderTotal;
        TextView tvOrderStatus;

        public OrderViewHolder(@NonNull View itemView) {
            super(itemView);

            tvOrderId = itemView.findViewById(R.id.tvOrderId);
            tvOrderDate = itemView.findViewById(R.id.tvOrderDate);
            tvOrderTotal = itemView.findViewById(R.id.tvOrderTotal);
            tvOrderStatus = itemView.findViewById(R.id.tvOrderStatus);
        }
    }
}
