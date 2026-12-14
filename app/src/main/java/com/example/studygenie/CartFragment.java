





package com.example.studygenie;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * US-15: Student's cart from carts/<uid>. Live list, remove items, total,
 * empty message, and a Checkout button that opens Smit's Stripe screen (US-16).
 */
public class CartFragment extends Fragment implements CartAdapter.OnRemoveListener {

    private RecyclerView recyclerCart;
    private LinearLayout layoutEmpty, layoutCheckout;
    private ProgressBar progressCart;
    private TextView txtTotal;
    private Button btnCheckout;
    private CartAdapter adapter;

    private DatabaseReference cartRef;
    private ValueEventListener cartListener;

    private double total = 0;
    private final NumberFormat priceFormat = NumberFormat.getCurrencyInstance(Locale.CANADA);

    public CartFragment() {
        super(R.layout.fragment_cart);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerCart = view.findViewById(R.id.recyclerCart);
        layoutEmpty = view.findViewById(R.id.layoutCartEmpty);
        layoutCheckout = view.findViewById(R.id.layoutCheckout);
        progressCart = view.findViewById(R.id.progressCart);
        txtTotal = view.findViewById(R.id.txtCartTotal);
        btnCheckout = view.findViewById(R.id.btnCheckout);

        adapter = new CartAdapter(this);
        recyclerCart.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerCart.setAdapter(adapter);

        btnCheckout.setOnClickListener(v -> checkout());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        cartRef = FirebaseDatabase.getInstance().getReference("carts").child(user.getUid());

        cartListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<CartItem> items = new ArrayList<>();
                total = 0;
                for (DataSnapshot child : snapshot.getChildren()) {
                    CartItem item = child.getValue(CartItem.class);
                    if (item != null) {
                        item.setCourseId(child.getKey());
                        items.add(item);
                        total += item.getPriceCad();
                    }
                }
                showCart(items);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progressCart.setVisibility(View.GONE);
                if (isAdded()) {
                    Toast.makeText(requireContext(),
                            "Could not load cart: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                }
            }
        };

        progressCart.setVisibility(View.VISIBLE);
        cartRef.addValueEventListener(cartListener);
    }

    private void showCart(List<CartItem> items) {
        progressCart.setVisibility(View.GONE);
        adapter.setItems(items);

        boolean empty = items.isEmpty();
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerCart.setVisibility(empty ? View.GONE : View.VISIBLE);
        layoutCheckout.setVisibility(empty ? View.GONE : View.VISIBLE);

        txtTotal.setText(priceFormat.format(total));
    }

    @Override
    public void onRemove(CartItem item) {
        if (cartRef == null || item.getCourseId() == null) {
            return;
        }
        cartRef.child(item.getCourseId()).removeValue()
                .addOnCompleteListener(task -> {
                    if (!isAdded()) {
                        return;
                    }
                    Toast.makeText(requireContext(),
                            task.isSuccessful() ? "Removed from cart" : "Could not remove item",
                            Toast.LENGTH_SHORT).show();
                });
    }

    // Smit's US-16 checkout screen opens here with the total.
    // When his screen exists, replace the Toast with something like:
    //   Intent intent = new Intent(requireContext(), CheckoutActivity.class);
    //   intent.putExtra("totalCad", total);
    //   startActivity(intent);
    private void checkout() {
        Toast.makeText(requireContext(),
                "Checkout (" + priceFormat.format(total) + ") comes in US-16",
                Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroyView() {
        if (cartRef != null && cartListener != null) {
            cartRef.removeEventListener(cartListener);
        }
        super.onDestroyView();
    }
}