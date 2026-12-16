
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

public class TeacherSaleAdapter
        extends RecyclerView.Adapter<TeacherSaleAdapter.SaleViewHolder> {

    private final List<TeacherSale> salesList;

    public TeacherSaleAdapter(List<TeacherSale> salesList) {
        this.salesList = salesList;
    }

    @NonNull
    @Override
    public SaleViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_teacher_sales, parent, false);

        return new SaleViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull SaleViewHolder holder,
            int position) {

        TeacherSale sale = salesList.get(position);

        // Display course title.
        holder.txtCourseTitle.setText(
                sale.getCourseTitle() != null
                        ? sale.getCourseTitle()
                        : "Unknown Course"
        );

        // Display student name.
        holder.txtStudentName.setText(
                "Student: " + (
                        sale.getStudentName() != null
                                ? sale.getStudentName()
                                : "Unknown Student"
                )
        );

        // Display purchase date.
        if (sale.getCreatedAt() != null) {

            SimpleDateFormat dateFormat =
                    new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.CANADA
                    );

            String date = dateFormat.format(
                    new Date(sale.getCreatedAt())
            );

            holder.txtSaleDate.setText("Date: " + date);

        } else {
            holder.txtSaleDate.setText("Date unavailable");
        }

        // Display individual course price.
        holder.txtSalePrice.setText(
                CurrencyHelper.formatCad(sale.getPriceCad())
        );
    }

    @Override
    public int getItemCount() {
        return salesList.size();
    }

    static class SaleViewHolder extends RecyclerView.ViewHolder {

        TextView txtCourseTitle;
        TextView txtStudentName;
        TextView txtSaleDate;
        TextView txtSalePrice;

        public SaleViewHolder(@NonNull View itemView) {
            super(itemView);

            txtCourseTitle =
                    itemView.findViewById(R.id.txtSaleCourseTitle);

            txtStudentName =
                    itemView.findViewById(R.id.txtSaleStudentName);

            txtSaleDate =
                    itemView.findViewById(R.id.txtSaleDate);

            txtSalePrice =
                    itemView.findViewById(R.id.txtSalePrice);
        }
    }
}
