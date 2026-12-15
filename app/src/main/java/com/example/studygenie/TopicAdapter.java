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
 * US-30 will add the Strong / Weak badge.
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

        if (topic.isPractised()) {
            int percent = (int) Math.round(topic.getCorrectRate() * 100);
            holder.txtDetails.setText(topic.getQuizzes() + (topic.getQuizzes() == 1 ? " quiz" : " quizzes")
                    + "  •  average " + percent + "%");
            holder.txtBadge.setText("\u2713 Practised");
            holder.txtBadge.setTextColor(Color.parseColor("#059669"));
        } else {
            holder.txtDetails.setText("Not practised yet");
            holder.txtBadge.setText("Start");
            holder.txtBadge.setTextColor(Color.parseColor("#4F46E5"));
        }

        holder.itemView.setOnClickListener(v -> listener.onTopicClick(topic));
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