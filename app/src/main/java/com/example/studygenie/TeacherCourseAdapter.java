package com.example.studygenie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * US-08: Shows the teacher's courses as cards with Edit and Delete buttons.
 */
public class TeacherCourseAdapter extends RecyclerView.Adapter<TeacherCourseAdapter.CourseViewHolder> {

    public interface OnCourseActionListener {
        void onEdit(Course course);
        void onDelete(Course course);
    }

    private final List<Course> courses = new ArrayList<>();
    private final OnCourseActionListener listener;
    private final NumberFormat priceFormat = NumberFormat.getCurrencyInstance(Locale.CANADA);

    public TeacherCourseAdapter(OnCourseActionListener listener) {
        this.listener = listener;
    }

    public void setCourses(List<Course> newCourses) {
        courses.clear();
        courses.addAll(newCourses);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CourseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_teacher_course, parent, false);
        return new CourseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CourseViewHolder holder, int position) {
        Course course = courses.get(position);

        holder.txtTitle.setText(course.getTitle());
        holder.txtMeta.setText(safe(course.getCategory()) + " • " + safe(course.getLevel()));
        holder.txtDescription.setText(course.getDescription());
        holder.txtPrice.setText(course.getPriceCad() == 0
                ? "Free"
                : priceFormat.format(course.getPriceCad()));

        holder.btnEdit.setOnClickListener(v -> listener.onEdit(course));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(course));
    }

    @Override
    public int getItemCount() {
        return courses.size();
    }

    private static String safe(String text) {
        return text == null ? "" : text;
    }

    static class CourseViewHolder extends RecyclerView.ViewHolder {
        final TextView txtTitle, txtMeta, txtDescription, txtPrice;
        final Button btnEdit, btnDelete;

        CourseViewHolder(@NonNull View itemView) {
            super(itemView);
            txtTitle = itemView.findViewById(R.id.txtCourseTitle);
            txtMeta = itemView.findViewById(R.id.txtCourseMeta);
            txtDescription = itemView.findViewById(R.id.txtCourseDescription);
            txtPrice = itemView.findViewById(R.id.txtCoursePrice);
            btnEdit = itemView.findViewById(R.id.btnEditCourse);
            btnDelete = itemView.findViewById(R.id.btnDeleteCourse);
        }
    }
}