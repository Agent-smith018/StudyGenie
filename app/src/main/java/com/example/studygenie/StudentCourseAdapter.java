


package com.example.studygenie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * US-12: Shows all courses to a Student (title, teacher, category, price).
 * Tapping a card will open the details screen (US-14).
 */
public class StudentCourseAdapter extends RecyclerView.Adapter<StudentCourseAdapter.ViewHolder> {

    public interface OnCourseClickListener {
        void onCourseClick(Course course);
    }

    private final List<Course> courses = new ArrayList<>();
    private final OnCourseClickListener listener;
    private final NumberFormat priceFormat = NumberFormat.getCurrencyInstance(Locale.CANADA);

    public StudentCourseAdapter(OnCourseClickListener listener) {
        this.listener = listener;
    }

    public void setCourses(List<Course> newCourses) {
        courses.clear();
        courses.addAll(newCourses);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_student_course, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Course course = courses.get(position);

        holder.txtTitle.setText(course.getTitle());
        holder.txtTeacher.setText("by " + safe(course.getTeacherName(), "Unknown teacher"));
        holder.txtCategory.setText(safe(course.getCategory(), "") + " • " + safe(course.getLevel(), ""));
        holder.txtPrice.setText(course.getPriceCad() == 0
                ? "Free"
                : priceFormat.format(course.getPriceCad()));

        holder.itemView.setOnClickListener(v -> listener.onCourseClick(course));
    }

    @Override
    public int getItemCount() {
        return courses.size();
    }

    private static String safe(String text, String fallback) {
        return text == null || text.isEmpty() ? fallback : text;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView txtTitle, txtTeacher, txtCategory, txtPrice;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtTitle = itemView.findViewById(R.id.txtBrowseTitle);
            txtTeacher = itemView.findViewById(R.id.txtBrowseTeacher);
            txtCategory = itemView.findViewById(R.id.txtBrowseCategory);
            txtPrice = itemView.findViewById(R.id.txtBrowsePrice);
        }
    }
}