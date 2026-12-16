
package com.example.studygenie;

import android.os.Bundle;
import android.view.View;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class SalesFragment extends Fragment {

    private TextView txtTotalEarnings;
    private RecyclerView rvTeacherSales;
    private ProgressBar progressSales;
    private LinearLayout layoutEmptySales;

    private TeacherSaleAdapter salesAdapter;
    private final List<TeacherSale> salesList = new ArrayList<>();

    private DatabaseReference salesReference;
    private ValueEventListener salesListener;

    public SalesFragment() {
        super(R.layout.fragment_sales);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        // Connect XML views.
        txtTotalEarnings = view.findViewById(R.id.txtTotalEarnings);
        rvTeacherSales = view.findViewById(R.id.rvTeacherSales);
        progressSales = view.findViewById(R.id.progressSales);
        layoutEmptySales = view.findViewById(R.id.layoutEmptySales);

        // Configure RecyclerView.
        rvTeacherSales.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        salesAdapter = new TeacherSaleAdapter(salesList);
        rvTeacherSales.setAdapter(salesAdapter);

        // Load the teacher's sales.
        loadTeacherSales();
    }

    private void loadTeacherSales() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        // Check whether a teacher is signed in.
        if (user == null) {
            showEmptyState();
            return;
        }

        // Show loading indicator.
        progressSales.setVisibility(View.VISIBLE);
        layoutEmptySales.setVisibility(View.GONE);
        rvTeacherSales.setVisibility(View.GONE);

        // Reference only the current teacher's sales.
        salesReference = FirebaseDatabase.getInstance()
                .getReference("teacherSales")
                .child(user.getUid());

        salesListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!isAdded()) {
                    return;
                }

                salesList.clear();

                double totalEarnings = 0.0;

                // Each child represents an order.
                for (DataSnapshot orderSnapshot : snapshot.getChildren()) {

                    // Each order can contain multiple course sales.
                    for (DataSnapshot saleSnapshot :
                            orderSnapshot.getChildren()) {

                        TeacherSale sale =
                                saleSnapshot.getValue(TeacherSale.class);

                        if (sale != null) {

                            salesList.add(sale);

                            // Add the individual course price.
                            totalEarnings += sale.getPriceCad();
                        }
                    }
                }

                // Sort sales by newest purchase first.
                Collections.sort(
                        salesList,
                        new Comparator<TeacherSale>() {
                            @Override
                            public int compare(
                                    TeacherSale first,
                                    TeacherSale second) {

                                long firstDate =
                                        first.getCreatedAt() != null
                                                ? first.getCreatedAt()
                                                : 0L;

                                long secondDate =
                                        second.getCreatedAt() != null
                                                ? second.getCreatedAt()
                                                : 0L;

                                return Long.compare(
                                        secondDate,
                                        firstDate
                                );
                            }
                        }
                );

                // Display total earnings.
                txtTotalEarnings.setText(
                        CurrencyHelper.formatCad(totalEarnings)
                );

                // Refresh the RecyclerView.
                salesAdapter.notifyDataSetChanged();

                // Hide loading indicator.
                progressSales.setVisibility(View.GONE);

                // Show sales or empty state.
                if (salesList.isEmpty()) {

                    rvTeacherSales.setVisibility(View.GONE);
                    layoutEmptySales.setVisibility(View.VISIBLE);

                } else {

                    rvTeacherSales.setVisibility(View.VISIBLE);
                    layoutEmptySales.setVisibility(View.GONE);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                if (!isAdded()) {
                    return;
                }

                progressSales.setVisibility(View.GONE);

                Toast.makeText(
                        requireContext(),
                        "Unable to load sales: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        // Listen for sales updates in Firebase.
        salesReference.addValueEventListener(salesListener);
    }

    private void showEmptyState() {

        if (!isAdded()) {
            return;
        }

        txtTotalEarnings.setText(
                CurrencyHelper.formatCad(0.0)
        );

        progressSales.setVisibility(View.GONE);
        rvTeacherSales.setVisibility(View.GONE);
        layoutEmptySales.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {

        // Remove Firebase listener to prevent memory leaks.
        if (salesReference != null && salesListener != null) {
            salesReference.removeEventListener(salesListener);
        }

        super.onDestroyView();
    }
}
