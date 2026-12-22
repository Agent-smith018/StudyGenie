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
import java.util.Locale;

/*
 * US-25: Improve the Orders screen with loading, empty and error states.
 * Existing functionality: Display the student's orders, newest first.
 * US-19: Order history shows the courses in each order (tap = open the course)
 *        and a summary of how many orders and how much was spent.
 */
public class OrdersFragment extends Fragment {

    private RecyclerView rvOrders;
    private LinearLayout layoutEmptyOrders, layoutOrdersError;
    private ProgressBar progressOrders;
    private TextView txtOrdersError;
    private TextView tvOrdersSubtitle; // US-19
    private Button btnRetryOrders;

    private OrderAdapter orderAdapter;
    private final List<Order> orderList = new ArrayList<>();

    // Keep Firebase references so the listener can be removed safely.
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

        // Connect Java variables to the existing XML views.
        rvOrders = view.findViewById(R.id.rvOrders);
        tvOrdersSubtitle = view.findViewById(R.id.tvOrdersSubtitle);
        layoutEmptyOrders = view.findViewById(R.id.layoutEmptyOrders);
        progressOrders = view.findViewById(R.id.progressOrders);

        // Connect the new error-state views added for US-25.
        layoutOrdersError = view.findViewById(R.id.layoutOrdersError);
        txtOrdersError = view.findViewById(R.id.txtOrdersError);
        btnRetryOrders = view.findViewById(R.id.btnRetryOrders);

        // Configure the RecyclerView to display vertical order cards.
        rvOrders.setLayoutManager(new LinearLayoutManager(requireContext()));

        // Create the adapter using the existing order list.
        // US-19: tapping a course inside an order opens its details
        orderAdapter = new OrderAdapter(orderList, this::openCourse);
        rvOrders.setAdapter(orderAdapter);

        // Allow the student to retry if Firebase cannot load their orders.
        btnRetryOrders.setOnClickListener(v -> loadStudentOrders());

        // Retrieve the student's orders from Firebase.
        loadStudentOrders();

        return view;
    }

    // Retrieve orders belonging to the currently authenticated student.
    private void loadStudentOrders() {

        // Remove an existing listener before retrying to prevent duplicates.
        if (ordersReference != null && ordersListener != null) {
            ordersReference.removeEventListener(ordersListener);
            ordersListener = null;
        }

        // Get the current Firebase user.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        // Show an error state when nobody is signed in.
        if (user == null) {
            showError("Please log in to view your orders.");
            return;
        }

        // Show the loading indicator while Firebase retrieves orders.
        showLoading();

        // Reference only this student's orders.
        ordersReference = FirebaseDatabase.getInstance()
                .getReference("orders")
                .child(user.getUid());

        // Listen for order changes in Realtime Database.
        ordersListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                // Ignore callbacks if the Fragment's view has been destroyed.
                if (!isAdded() || getView() == null) {
                    return;
                }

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

                // US-19: summary under the title
                updateSummary();

                // Display either the orders list or the empty state.
                if (orderList.isEmpty()) {
                    showEmpty();
                } else {
                    showOrders();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                // Ignore callbacks if the Fragment's view is no longer available.
                if (!isAdded() || getView() == null) {
                    return;
                }

                // Show a retry option instead of only displaying a Toast.
                showError("Unable to load orders. Please try again.");
            }
        };

        // Attach the listener to Firebase.
        ordersReference.addValueEventListener(ordersListener);
    }

    // US-19: "3 orders • CAD $120.00 spent"
    private void updateSummary() {
        if (tvOrdersSubtitle == null) {
            return;
        }
        if (orderList.isEmpty()) {
            tvOrdersSubtitle.setText("Your purchased courses and payment history");
            return;
        }
        double total = 0;
        int courses = 0;
        for (Order order : orderList) {
            total += order.getTotalCad();
            courses += order.getItemList().size();
        }
        String text = orderList.size() + (orderList.size() == 1 ? " order" : " orders");
        if (courses > 0) {
            text += "  \u2022  " + courses + (courses == 1 ? " course" : " courses");
        }
        text += String.format(Locale.CANADA, "  \u2022  CAD $%.2f spent", total);
        tvOrdersSubtitle.setText(text);
    }

    // US-19: open a purchased course (shows "Already purchased" + Study with AI)
    private void openCourse(OrderItem item) {
        if (!isAdded()) {
            return;
        }
        Intent intent = new Intent(requireContext(), CourseDetailsActivity.class);
        intent.putExtra(Course.EXTRA_COURSE_ID, item.getCourseId());
        startActivity(intent);
    }

    // US-25: Display loading while Firebase retrieves the orders.
    private void showLoading() {
        progressOrders.setVisibility(View.VISIBLE);
        rvOrders.setVisibility(View.GONE);
        layoutEmptyOrders.setVisibility(View.GONE);
        layoutOrdersError.setVisibility(View.GONE);
    }

    // Display the RecyclerView after orders load successfully.
    private void showOrders() {
        progressOrders.setVisibility(View.GONE);
        layoutOrdersError.setVisibility(View.GONE);
        layoutEmptyOrders.setVisibility(View.GONE);
        rvOrders.setVisibility(View.VISIBLE);
    }

    // Display the empty message when Firebase returns no orders.
    private void showEmpty() {
        progressOrders.setVisibility(View.GONE);
        layoutOrdersError.setVisibility(View.GONE);
        rvOrders.setVisibility(View.GONE);
        layoutEmptyOrders.setVisibility(View.VISIBLE);
    }

    // US-25: Display an error message and allow the student to retry.
    private void showError(String message) {
        progressOrders.setVisibility(View.GONE);
        rvOrders.setVisibility(View.GONE);
        layoutEmptyOrders.setVisibility(View.GONE);

        txtOrdersError.setText(message);
        layoutOrdersError.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {

        // Remove the Firebase listener to avoid memory leaks.
        if (ordersReference != null && ordersListener != null) {
            ordersReference.removeEventListener(ordersListener);
        }

        ordersListener = null;

        // Release references to views belonging to the destroyed Fragment view.
        rvOrders = null;
        layoutEmptyOrders = null;
        layoutOrdersError = null;
        progressOrders = null;
        txtOrdersError = null;
        tvOrdersSubtitle = null;
        btnRetryOrders = null;
        orderAdapter = null;

        super.onDestroyView();
    }
}