
package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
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

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

/*
 * US-15: Student cart with live items, removal, total and checkout.
 * US-17: Display prices in the selected currency while keeping payment in CAD.
 * US-25: Add loading, empty and error states with retry support.
 */
public class CartFragment extends Fragment implements CartAdapter.OnRemoveListener {

    private RecyclerView recyclerCart;
    private LinearLayout layoutEmpty, layoutCheckout, layoutError;
    private ProgressBar progressCart;
    private TextView txtTotal, txtCurrency, txtChargedInCad, txtCartError;
    private Button btnCheckout, btnRetryCart;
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

        // Connect the Fragment to its existing cart layout views.
        recyclerCart = view.findViewById(R.id.recyclerCart);
        layoutEmpty = view.findViewById(R.id.layoutCartEmpty);
        layoutCheckout = view.findViewById(R.id.layoutCheckout);
        progressCart = view.findViewById(R.id.progressCart);
        txtTotal = view.findViewById(R.id.txtCartTotal);
        btnCheckout = view.findViewById(R.id.btnCheckout);
        txtCurrency = view.findViewById(R.id.txtCartCurrency);
        txtChargedInCad = view.findViewById(R.id.txtChargedInCad);

        // Connect the new error-state views added for US-25.
        layoutError = view.findViewById(R.id.layoutCartError);
        txtCartError = view.findViewById(R.id.txtCartError);
        btnRetryCart = view.findViewById(R.id.btnRetryCart);

        // Configure the RecyclerView to display cart items vertically.
        adapter = new CartAdapter(this);
        recyclerCart.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerCart.setAdapter(adapter);

        // Open the existing Stripe checkout screen when the user taps Checkout.
        btnCheckout.setOnClickListener(v -> checkout());

        // Allow the user to retry loading the cart after a Firebase error.
        btnRetryCart.setOnClickListener(v -> loadCart());

        // US-17: Open the currency picker and refresh displayed prices.
        txtCurrency.setOnClickListener(v ->
                CurrencyHelper.showPicker(requireContext(), this::refreshPrices));

        // Load exchange rates in the background without blocking cart loading.
        CurrencyHelper.loadRates(success -> {
            if (isAdded() && getView() != null) {
                refreshPrices();
            }
        });

        // Start loading the student's cart from Firebase.
        loadCart();
    }

    // US-25: Keep cart loading in one method so the Retry button can reuse it.
    private void loadCart() {

        // Remove the previous listener before attaching another one during a retry.
        if (cartRef != null && cartListener != null) {
            cartRef.removeEventListener(cartListener);
            cartListener = null;
        }

        // Check whether a student is currently signed in.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            showError("Please log in to view your cart.");
            return;
        }

        // Show the loading indicator and hide other cart states.
        showLoading();

        // Reference the signed-in student's cart in Firebase.
        cartRef = FirebaseDatabase.getInstance()
                .getReference("carts")
                .child(user.getUid());

        // Listen for live changes to the student's cart.
        cartListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                // Ignore callbacks if the Fragment's view has already been destroyed.
                if (!isAdded() || getView() == null) {
                    return;
                }

                List<CartItem> items = new ArrayList<>();
                total = 0;

                // Convert each Firebase cart entry into a CartItem.
                for (DataSnapshot child : snapshot.getChildren()) {
                    CartItem item = child.getValue(CartItem.class);

                    if (item != null) {
                        item.setCourseId(child.getKey());
                        items.add(item);
                        total += item.getPriceCad();
                    }
                }

                // Update the cart list, empty state and total.
                showCart(items);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                // Ignore the callback if the Fragment is no longer visible.
                if (!isAdded() || getView() == null) {
                    return;
                }

                // Show a useful error message instead of leaving the user with a blank screen.
                showError("Could not load your cart. Please try again.");
            }
        };

        // Attach the listener after preparing the loading state.
        cartRef.addValueEventListener(cartListener);
    }

    // US-25: Display the loading indicator while Firebase retrieves cart data.
    private void showLoading() {
        progressCart.setVisibility(View.VISIBLE);
        recyclerCart.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutCheckout.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
    }

    // Update the screen after Firebase successfully returns cart data.
    private void showCart(List<CartItem> items) {
        progressCart.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);

        adapter.setItems(items);

        // Display the empty message when the cart contains no items.
        boolean empty = items.isEmpty();

        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerCart.setVisibility(empty ? View.GONE : View.VISIBLE);
        layoutCheckout.setVisibility(empty ? View.GONE : View.VISIBLE);

        // Refresh item prices and the total using the selected currency.
        refreshPrices();
    }

    // US-25: Display an error message and provide a way to retry loading.
    private void showError(String message) {
        progressCart.setVisibility(View.GONE);
        recyclerCart.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutCheckout.setVisibility(View.GONE);

        txtCartError.setText(message);
        layoutError.setVisibility(View.VISIBLE);
    }

    // US-17: Redraw item prices and the total in the selected currency.
    private void refreshPrices() {

        // Do not update views after the Fragment's view has been destroyed.
        if (!isAdded() || getView() == null) {
            return;
        }

        String code = CurrencyHelper.getSelected(requireContext());
        txtCurrency.setText(code + " ▾");
        txtTotal.setText(CurrencyHelper.format(requireContext(), total));
        adapter.notifyDataSetChanged();

        // Stripe charges in CAD, so explain the actual charge when another currency is displayed.
        boolean showingOther = !"CAD".equals(code) && CurrencyHelper.hasRates();

        txtChargedInCad.setVisibility(showingOther ? View.VISIBLE : View.GONE);
        txtChargedInCad.setText(
                "You will be charged " + CurrencyHelper.formatCad(total) + " (CAD)"
        );
    }

    @Override
    public void onRemove(CartItem item) {

        // Validate the item and Firebase reference before attempting removal.
        if (cartRef == null || item == null || item.getCourseId() == null) {
            return;
        }

        // Remove the selected course from the student's Firebase cart.
        cartRef.child(item.getCourseId()).removeValue()
                .addOnCompleteListener(task -> {

                    // Avoid displaying a Toast if the Fragment is no longer active.
                    if (!isAdded() || getView() == null) {
                        return;
                    }

                    Toast.makeText(
                            requireContext(),
                            task.isSuccessful()
                                    ? "Removed from cart"
                                    : "Could not remove item",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    // Open the existing checkout screen using the actual CAD total.
    private void checkout() {

        // Prevent checkout when the cart is empty or the total is invalid.
        if (total <= 0) {
            Toast.makeText(
                    requireContext(),
                    "Your cart is empty",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        // Preserve the existing Stripe checkout flow and CAD amount.
        Intent intent = new Intent(requireContext(), Checkout.class);
        intent.putExtra("totalCad", total);
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {

        // Detach the Firebase listener to prevent updates to a destroyed view.
        if (cartRef != null && cartListener != null) {
            cartRef.removeEventListener(cartListener);
        }

        cartListener = null;

        // Release view references when the Fragment's view is destroyed.
        recyclerCart = null;
        layoutEmpty = null;
        layoutCheckout = null;
        layoutError = null;
        progressCart = null;
        txtTotal = null;
        txtCurrency = null;
        txtChargedInCad = null;
        txtCartError = null;
        btnCheckout = null;
        btnRetryCart = null;
        adapter = null;

        super.onDestroyView();
    }
}
