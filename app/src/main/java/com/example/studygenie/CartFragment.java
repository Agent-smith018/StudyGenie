package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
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

import java.util.ArrayList;
import java.util.List;

/**
 * US-15: Student's cart from carts/<uid>. Live list, remove items, total,
 * empty message, and a Checkout button that opens Smit's Stripe screen (US-16).
 * US-17: Prices and total shown in the chosen currency (payment stays in CAD).
 */
public class CartFragment extends Fragment implements CartAdapter.OnRemoveListener {

    private RecyclerView recyclerCart;
    private LinearLayout layoutEmpty, layoutCheckout;
    private ProgressBar progressCart;
    private TextView txtTotal, txtCurrency, txtChargedInCad;
    private Button btnCheckout;
    private CartAdapter adapter;

    private DatabaseReference cartRef;
    private ValueEventListener cartListener;

    private double total = 0;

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
        txtCurrency = view.findViewById(R.id.txtCartCurrency);
        txtChargedInCad = view.findViewById(R.id.txtChargedInCad);

        adapter = new CartAdapter(this);
        recyclerCart.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerCart.setAdapter(adapter);

        btnCheckout.setOnClickListener(v -> checkout());

        // US-17: currency picker, and load today's rates in the background
        txtCurrency.setOnClickListener(v ->
                CurrencyHelper.showPicker(requireContext(), this::refreshPrices));
        CurrencyHelper.loadRates(success -> {
            if (isAdded()) {
                refreshPrices();
            }
        });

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

        refreshPrices();
    }

    // US-17: redraw item prices and the total in the chosen currency
    private void refreshPrices() {
        String code = CurrencyHelper.getSelected(requireContext());
        txtCurrency.setText(code + " \u25BE");
        txtTotal.setText(CurrencyHelper.format(requireContext(), total));
        adapter.notifyDataSetChanged();

        // Stripe charges in CAD, so say so when another currency is shown
        boolean showingOther = !"CAD".equals(code) && CurrencyHelper.hasRates();
        txtChargedInCad.setVisibility(showingOther ? View.VISIBLE : View.GONE);
        txtChargedInCad.setText("You will be charged "
                + CurrencyHelper.formatCad(total) + " (CAD)");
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


    private void checkout() {
        if (total <= 0) {
            Toast.makeText(requireContext(),
                    "Your cart is empty",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(requireContext(), Checkout.class);
        intent.putExtra("totalCad", total);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        if (cartRef != null && cartListener != null) {
            cartRef.removeEventListener(cartListener);
        }
        super.onDestroyView();
    }
}