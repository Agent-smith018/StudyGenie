package com.example.studygenie;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class OrdersFragment extends Fragment {
    private RecyclerView rvOrders;
    private LinearLayout layoutEmptyOrders;
    private ProgressBar progressOrders;

    private OrderAdapter orderAdapter;
    private final List<Order> orderList = new ArrayList<>();

    // Firebase listener reference, used to remove the listener when needed.
    private DatabaseReference ordersReference;
    private ValueEventListener ordersListener;

    public OrdersFragment() {
        // Required empty public constructor.
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState
    ) {

        // Inflate the Orders screen layout.
        View view = inflater.inflate(
                R.layout.fragment_orders,
                container,
                false
        );

        // Connect Java variables to the XML views.
        rvOrders = view.findViewById(R.id.rvOrders);
        layoutEmptyOrders = view.findViewById(R.id.layoutEmptyOrders);
        progressOrders = view.findViewById(R.id.progressOrders);

        // Configure the RecyclerView to display vertical order cards.
        rvOrders.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Create the adapter using the order list.
        orderAdapter = new OrderAdapter(orderList);
        rvOrders.setAdapter(orderAdapter);

        // Retrieve the student's orders from Firebase.
        loadStudentOrders();

        return view;
    }

    // Retrieve orders belonging to the currently authenticated student.
    private void loadStudentOrders() {

        // Get the current Firebase user.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        // Stop if nobody is signed in.
        if (user == null) {

            progressOrders.setVisibility(View.GONE);
            layoutEmptyOrders.setVisibility(View.VISIBLE);
            rvOrders.setVisibility(View.GONE);

            return;
        }

        // Show the loading indicator while Firebase retrieves orders.
        progressOrders.setVisibility(View.VISIBLE);
        layoutEmptyOrders.setVisibility(View.GONE);
        rvOrders.setVisibility(View.GONE);

        // Reference only this student's orders.
        ordersReference = FirebaseDatabase.getInstance()
                .getReference("orders")
                .child(user.getUid());

        // Listen for order changes in Realtime Database.
        ordersListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                // Clear the previous list before loading fresh data.
                orderList.clear();

                // Convert each Firebase order into an Order object.
                for (DataSnapshot orderSnapshot : snapshot.getChildren()) {

                    Order order = orderSnapshot.getValue(Order.class);

                    if (order != null) {

                        // Use the Firebase key if orderId is missing.
                        if (order.getOrderId() == null) {
                            order.setOrderId(orderSnapshot.getKey());
                        }

                        orderList.add(order);
                    }
                }

                // Sort orders by creation time, newest first.
                Collections.sort(orderList, new Comparator<Order>() {
                    @Override
                    public int compare(Order first, Order second) {

                        long firstTime = first.getCreatedAt() != null
                                ? first.getCreatedAt()
                                : 0L;

                        long secondTime = second.getCreatedAt() != null
                                ? second.getCreatedAt()
                                : 0L;

                        return Long.compare(secondTime, firstTime);
                    }
                });

                // Notify RecyclerView that its data has changed.
                orderAdapter.notifyDataSetChanged();

                // Hide the loading indicator.
                progressOrders.setVisibility(View.GONE);

                // Display either the orders list or the empty state.
                if (orderList.isEmpty()) {

                    rvOrders.setVisibility(View.GONE);
                    layoutEmptyOrders.setVisibility(View.VISIBLE);

                } else {

                    rvOrders.setVisibility(View.VISIBLE);
                    layoutEmptyOrders.setVisibility(View.GONE);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                // Hide the loading indicator if Firebase returns an error.
                if (!isAdded()) {
                    return;
                }

                progressOrders.setVisibility(View.GONE);

                Toast.makeText(
                        requireContext(),
                        "Unable to load orders: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        // Attach the listener to Firebase.
        ordersReference.addValueEventListener(ordersListener);
    }

    @Override
    public void onDestroyView() {


        // Remove the Firebase listener to avoid memory leaks.
        if (ordersReference != null && ordersListener != null) {
            ordersReference.removeEventListener(ordersListener);
        }

        super.onDestroyView();
    }

}
