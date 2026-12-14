


package com.example.studygenie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * US-15: Shows the items in the student's cart with a Remove button.
 */
public class CartAdapter extends RecyclerView.Adapter<CartAdapter.ViewHolder> {

    public interface OnRemoveListener {
        void onRemove(CartItem item);
    }

    private final List<CartItem> items = new ArrayList<>();
    private final OnRemoveListener listener;
    private final NumberFormat priceFormat = NumberFormat.getCurrencyInstance(Locale.CANADA);

    public CartAdapter(OnRemoveListener listener) {
        this.listener = listener;
    }

    public void setItems(List<CartItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_cart, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CartItem item = items.get(position);

        holder.txtTitle.setText(item.getTitle());
        holder.txtTeacher.setText("by " + (item.getTeacherName() != null ? item.getTeacherName() : "Unknown"));
        holder.txtPrice.setText(item.getPriceCad() == 0
                ? "Free"
                : priceFormat.format(item.getPriceCad()));

        holder.btnRemove.setOnClickListener(v -> listener.onRemove(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView txtTitle, txtTeacher, txtPrice;
        final ImageButton btnRemove;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtTitle = itemView.findViewById(R.id.txtCartTitle);
            txtTeacher = itemView.findViewById(R.id.txtCartTeacher);
            txtPrice = itemView.findViewById(R.id.txtCartPrice);
            btnRemove = itemView.findViewById(R.id.btnCartRemove);
        }
    }
}