package com.example.studygenie;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * US-29: One card per topic, with the student's progress on it.
 * US-30: Level from the ML model after 2 quizzes:
 *   Not enough data / Needs practice / Getting there / Mastered.
 */
public class TopicAdapter extends RecyclerView.Adapter<TopicAdapter.ViewHolder> {

    public interface OnTopicClickListener {
        void onTopicClick(TopicStats topic);
    }

    private final List<TopicStats> topics = new ArrayList<>();
    private final OnTopicClickListener listener;

    public TopicAdapter(OnTopicClickListener listener) {
        this.listener = listener;
    }

    public void setTopics(List<TopicStats> newTopics) {
        topics.clear();
        topics.addAll(newTopics);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_study_topic, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TopicStats topic = topics.get(position);

        holder.txtName.setText((topic.getIndex() + 1) + ". " + topic.getName());

        int average = (int) Math.round(topic.getCorrectRate() * 100);
        String quizzes = topic.getQuizzes() + (topic.getQuizzes() == 1 ? " quiz" : " quizzes");

        switch (topic.getLevel()) {
            case NOT_STARTED:
                holder.txtDetails.setText("Not practised yet");
                setBadge(holder, "Start", "#4F46E5");
                break;

            case NOT_ENOUGH_DATA:
                int left = Math.max(1, TopicStats.MIN_QUIZZES_FOR_LEVEL - topic.getQuizzes());
                holder.txtDetails.setText(quizzes + "  \u2022  average " + average + "%  \u2022  "
                        + left + " more " + (left == 1 ? "quiz" : "quizzes") + " to see your level");
                setBadge(holder, "\u26AA Not enough data", "#64748B");
                break;

            default:
                int predicted = Math.round(topic.getPrediction() * 100);
                holder.txtDetails.setText(quizzes + "  \u2022  average " + average
                        + "%  \u2022  predicted next: " + predicted + "%");
                if (topic.getLevel() == TopicStats.Level.NEEDS_PRACTICE) {
                    setBadge(holder, "\uD83D\uDD34 Needs practice", "#DC2626");
                } else if (topic.getLevel() == TopicStats.Level.GETTING_THERE) {
                    setBadge(holder, "\uD83D\uDFE1 Getting there", "#D97706");
                } else {
                    setBadge(holder, "\uD83D\uDFE2 Mastered", "#059669");
                }
                break;
        }

        holder.itemView.setOnClickListener(v -> listener.onTopicClick(topic));
    }

    private static void setBadge(ViewHolder holder, String text, String color) {
        holder.txtBadge.setText(text);
        holder.txtBadge.setTextColor(Color.parseColor(color));
    }

    @Override
    public int getItemCount() {
        return topics.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView txtName, txtDetails, txtBadge;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtName = itemView.findViewById(R.id.txtTopicName);
            txtDetails = itemView.findViewById(R.id.txtTopicDetails);
            txtBadge = itemView.findViewById(R.id.txtTopicBadge);
        }
    }
}