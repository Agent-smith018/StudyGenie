package com.example.studygenie;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * US-21: Cards for the student's purchased courses, with
 * "Open course" (teacher's content link) and "Study with AI".
 */
public class MyLearningAdapter extends RecyclerView.Adapter<MyLearningAdapter.ViewHolder> {

    public interface OnLearningActionListener {
        void onOpenContent(Course course);
        void onStudyWithAi(Course course);
        void onShowDetails(Course course);
    }

    private final List<MyLearningEntry> entries = new ArrayList<>();
    private final OnLearningActionListener listener;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd MMM yyyy", Locale.CANADA);

    public MyLearningAdapter(OnLearningActionListener listener) {
        this.listener = listener;
    }

    public void setEntries(List<MyLearningEntry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_my_learning, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MyLearningEntry entry = entries.get(position);
        Course course = entry.getCourse();

        holder.txtTitle.setText(course.getTitle());
        holder.txtTeacher.setText("by " + valueOr(course.getTeacherName(), "Unknown teacher"));
        holder.txtMeta.setText(valueOr(course.getCategory(), "-") + "  \u2022  "
                + valueOr(course.getLevel(), "-"));

        if (entry.getEnrolledAt() > 0) {
            holder.txtPurchased.setVisibility(View.VISIBLE);
            holder.txtPurchased.setText("Purchased " + dateFormat.format(new Date(entry.getEnrolledAt())));
        } else {
            holder.txtPurchased.setVisibility(View.GONE);
        }

        boolean hasContent = course.getContentUrl() != null && !course.getContentUrl().trim().isEmpty();
        holder.btnOpen.setEnabled(hasContent);

        holder.btnOpen.setOnClickListener(v -> listener.onOpenContent(course));
        holder.btnStudy.setOnClickListener(v -> listener.onStudyWithAi(course));
        holder.itemView.setOnClickListener(v -> listener.onShowDetails(course));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    private static String valueOr(String text, String fallback) {
        return text == null || text.isEmpty() ? fallback : text;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView txtTitle, txtTeacher, txtMeta, txtPurchased;
        final Button btnOpen, btnStudy;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtTitle = itemView.findViewById(R.id.txtLearningTitle);
            txtTeacher = itemView.findViewById(R.id.txtLearningTeacher);
            txtMeta = itemView.findViewById(R.id.txtLearningMeta);
            txtPurchased = itemView.findViewById(R.id.txtLearningPurchased);
            btnOpen = itemView.findViewById(R.id.btnLearningOpen);
            btnStudy = itemView.findViewById(R.id.btnLearningStudy);
        }
    }
}