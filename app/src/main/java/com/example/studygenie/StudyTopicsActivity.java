package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

/**
 * US-29: "Study with AI" - topic list for a purchased course.
 * - First visit: the AI splits the course into topics, saved in
 *   studyTopics/<uid>/<courseId>/topics so they never change.
 * - Shows the student's progress on each topic from quizHistory/<uid>/<courseId>.
 * - After ALL topics are practised, US-30 (ML) will show Strong / Weak.
 */
public class StudyTopicsActivity extends AppCompatActivity
        implements TopicAdapter.OnTopicClickListener {

    public static final String EXTRA_TOPIC_INDEX = "topicIndex";
    public static final String EXTRA_TOPIC_NAME = "topicName";

    private TextView txtCourseTitle, txtProgress, txtInfo, txtStatus;
    private ProgressBar progressTopics;
    private Button btnRetry;
    private RecyclerView recyclerTopics;
    private TopicAdapter adapter;

    private String courseId;
    private Course course;
    private List<String> topicNames = new ArrayList<>();

    private DatabaseReference topicsRef;
    private DatabaseReference historyRef;
    private ValueEventListener historyListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_study_topics);

        MaterialToolbar toolbar = findViewById(R.id.toolbarStudyTopics);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Study with AI");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        txtCourseTitle = findViewById(R.id.txtTopicsCourseTitle);
        txtProgress = findViewById(R.id.txtTopicsProgress);
        txtInfo = findViewById(R.id.txtTopicsInfo);
        txtStatus = findViewById(R.id.txtTopicsStatus);
        progressTopics = findViewById(R.id.progressTopics);
        btnRetry = findViewById(R.id.btnRetryTopics);
        recyclerTopics = findViewById(R.id.recyclerTopics);

        adapter = new TopicAdapter(this);
        recyclerTopics.setLayoutManager(new LinearLayoutManager(this));
        recyclerTopics.setAdapter(adapter);

        btnRetry.setOnClickListener(v -> generateTopics());

        courseId = getIntent().getStringExtra(Course.EXTRA_COURSE_ID);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (courseId == null || user == null) {
            Toast.makeText(this, "Course not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        FirebaseDatabase db = FirebaseDatabase.getInstance();
        topicsRef = db.getReference("studyTopics").child(user.getUid()).child(courseId).child("topics");
        historyRef = db.getReference("quizHistory").child(user.getUid()).child(courseId);

        loadCourse();
    }

    private void loadCourse() {
        showStatus("Loading course...", true);

        FirebaseDatabase.getInstance().getReference("courses").child(courseId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        course = snapshot.getValue(Course.class);
                        if (course == null) {
                            Toast.makeText(StudyTopicsActivity.this,
                                    "This course is no longer available", Toast.LENGTH_LONG).show();
                            finish();
                            return;
                        }
                        course.setCourseId(snapshot.getKey());
                        txtCourseTitle.setText(course.getTitle());
                        loadTopics();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        showError("Could not load course: " + error.getMessage());
                    }
                });
    }

    // Saved topics, or ask the AI the first time
    private void loadTopics() {
        topicsRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<String> saved = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    String name = child.getValue(String.class);
                    if (name != null) {
                        saved.add(name);
                    }
                }

                if (saved.isEmpty()) {
                    generateTopics();
                } else {
                    onTopicsReady(saved);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Could not load topics: " + error.getMessage());
            }
        });
    }

    private void generateTopics() {
        if (course == null) {
            return;
        }
        showStatus("AI is preparing the topics for this course...", true);

        AiStudyHelper.generateTopics(this, course, new AiStudyHelper.TopicsCallback() {
            @Override
            public void onSuccess(List<String> topics) {
                // Save once, so the topics stay the same every time
                topicsRef.setValue(topics);
                onTopicsReady(topics);
            }

            @Override
            public void onError(String message) {
                showError(message);
            }
        });
    }

    private void onTopicsReady(List<String> topics) {
        topicNames = topics;
        txtStatus.setVisibility(View.GONE);
        progressTopics.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);
        recyclerTopics.setVisibility(View.VISIBLE);
        listenToHistory();
    }

    // Live: progress updates as soon as a quiz is saved
    private void listenToHistory() {
        if (historyListener != null) {
            return;
        }

        historyListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<TopicStats> stats = new ArrayList<>();
                for (int i = 0; i < topicNames.size(); i++) {
                    stats.add(new TopicStats(i, topicNames.get(i)));
                }

                // quizHistory/<uid>/<courseId>/t<index>/<attemptId>
                for (int i = 0; i < topicNames.size(); i++) {
                    DataSnapshot topicHistory = snapshot.child("t" + i);
                    for (DataSnapshot attempt : topicHistory.getChildren()) {
                        Integer score = attempt.child("score").getValue(Integer.class);
                        Integer total = attempt.child("total").getValue(Integer.class);
                        Long takenAt = attempt.child("takenAt").getValue(Long.class);
                        if (score != null && total != null) {
                            stats.get(i).addAttempt(score, total, takenAt != null ? takenAt : 0L);
                        }
                    }
                }

                adapter.setTopics(stats);
                updateProgress(stats);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(StudyTopicsActivity.this,
                        "Could not load your progress: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        };
        historyRef.addValueEventListener(historyListener);
    }

    private void updateProgress(List<TopicStats> stats) {
        int practised = 0;
        for (TopicStats s : stats) {
            if (s.isPractised()) {
                practised++;
            }
        }

        txtProgress.setText("Practised " + practised + " of " + stats.size() + " topics");

        if (practised < stats.size()) {
            txtInfo.setText("Practise every topic at least once to see your strong and weak topics.");
        } else {
            // US-30 replaces this with the ML prediction
            txtInfo.setText("All topics practised! Your strong and weak topics will appear here.");
        }
    }

    @Override
    public void onTopicClick(TopicStats topic) {
        Intent intent = new Intent(this, AiStudyActivity.class);
        intent.putExtra(Course.EXTRA_COURSE_ID, courseId);
        intent.putExtra(EXTRA_TOPIC_INDEX, topic.getIndex());
        intent.putExtra(EXTRA_TOPIC_NAME, topic.getName());
        startActivity(intent);
    }

    private void showStatus(String message, boolean loading) {
        txtStatus.setVisibility(View.VISIBLE);
        txtStatus.setText(message);
        progressTopics.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRetry.setVisibility(View.GONE);
        recyclerTopics.setVisibility(View.GONE);
    }

    private void showError(String message) {
        txtStatus.setVisibility(View.VISIBLE);
        txtStatus.setText(message);
        progressTopics.setVisibility(View.GONE);
        btnRetry.setVisibility(View.VISIBLE);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        if (historyRef != null && historyListener != null) {
            historyRef.removeEventListener(historyListener);
        }
        super.onDestroy();
    }
}