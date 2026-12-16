package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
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
 * - First visit: the AI suggests starting topics, saved in
 *   studyTopics/<uid>/<courseId>/topics.
 * - The student can add their own topic; the AI first checks it is part of THIS course
 *   (so one course can't be used to study other subjects) and matches duplicates.
 * - Progress per topic from quizHistory/<uid>/<courseId>/t<index>.
 * US-30: After 2 quizzes on a topic, the ML model shows its level.
 */
public class StudyTopicsActivity extends AppCompatActivity
        implements TopicAdapter.OnTopicClickListener {

    public static final String EXTRA_TOPIC_INDEX = "topicIndex";
    public static final String EXTRA_TOPIC_NAME = "topicName";

    private static final int MAX_TOPICS = 20;
    private static final int MAX_TOPIC_TEXT = 80;

    private TextView txtCourseTitle, txtProgress, txtInfo, txtStatus;
    private ProgressBar progressTopics;
    private Button btnRetry, btnAddTopic;
    private EditText edtCustomTopic;
    private View layoutCustomTopic;
    private RecyclerView recyclerTopics;
    private TopicAdapter adapter;

    private String courseId;
    private Course course;
    private List<String> topicNames = new ArrayList<>();

    private DatabaseReference topicsRef;
    private DatabaseReference historyRef;
    private ValueEventListener historyListener;
    private DataSnapshot lastHistory; // so the list can be rebuilt when a topic is added

    private WeakTopicPredictor predictor; // US-30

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
        layoutCustomTopic = findViewById(R.id.layoutCustomTopic);
        edtCustomTopic = findViewById(R.id.edtCustomTopic);
        btnAddTopic = findViewById(R.id.btnAddCustomTopic);

        adapter = new TopicAdapter(this);
        recyclerTopics.setLayoutManager(new LinearLayoutManager(this));
        recyclerTopics.setAdapter(adapter);

        btnRetry.setOnClickListener(v -> generateTopics());
        btnAddTopic.setOnClickListener(v -> addCustomTopic());

        // US-30: load the ML model from assets
        try {
            predictor = new WeakTopicPredictor(this);
            predictor.logSelfTest();
        } catch (Exception e) {
            Log.e("WeakTopicPredictor", "Could not load the model", e);
            predictor = null; // the screen still works, just without levels
        }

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

    // Saved topics, or ask the AI for starting topics the first time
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
        topicNames = new ArrayList<>(topics);
        txtStatus.setVisibility(View.GONE);
        progressTopics.setVisibility(View.GONE);
        btnRetry.setVisibility(View.GONE);
        recyclerTopics.setVisibility(View.VISIBLE);
        layoutCustomTopic.setVisibility(View.VISIBLE);
        listenToHistory();
    }

    // ---------- Student's own topic ----------

    private void addCustomTopic() {
        if (course == null || topicNames.isEmpty()) {
            return;
        }

        String text = edtCustomTopic.getText().toString().trim();
        if (text.isEmpty()) {
            edtCustomTopic.setError("Type a topic, e.g. Arrays");
            edtCustomTopic.requestFocus();
            return;
        }
        if (text.length() > MAX_TOPIC_TEXT) {
            edtCustomTopic.setError("Keep it short (max " + MAX_TOPIC_TEXT + " characters)");
            edtCustomTopic.requestFocus();
            return;
        }

        // Exactly the same name: open it, no need to ask the AI
        for (int i = 0; i < topicNames.size(); i++) {
            if (topicNames.get(i).equalsIgnoreCase(text)) {
                edtCustomTopic.setText("");
                openTopic(i, topicNames.get(i));
                return;
            }
        }

        setCheckingTopic(true);
        AiStudyHelper.checkTopic(this, course, text, topicNames, new AiStudyHelper.TopicCheckCallback() {
            @Override
            public void onAccepted(String topicName, int existingIndex) {
                setCheckingTopic(false);
                edtCustomTopic.setText("");

                if (existingIndex >= 0) {
                    Toast.makeText(StudyTopicsActivity.this,
                            "You already have this topic: " + topicName, Toast.LENGTH_SHORT).show();
                    openTopic(existingIndex, topicName);
                    return;
                }
                if (topicNames.size() >= MAX_TOPICS) {
                    new AlertDialog.Builder(StudyTopicsActivity.this)
                            .setTitle("Topic list is full")
                            .setMessage("You can have up to " + MAX_TOPICS + " topics in this course.")
                            .setPositiveButton("OK", null)
                            .show();
                    return;
                }
                saveNewTopic(topicName);
            }

            @Override
            public void onRejected(String reason) {
                setCheckingTopic(false);
                new AlertDialog.Builder(StudyTopicsActivity.this)
                        .setTitle("Not part of this course")
                        .setMessage(reason + "\n\nYou can only practise topics from \""
                                + course.getTitle() + "\".")
                        .setPositiveButton("OK", null)
                        .show();
            }

            @Override
            public void onError(String message) {
                setCheckingTopic(false);
                Toast.makeText(StudyTopicsActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    // New topics are always added at the END, so t<index> in quizHistory never changes
    private void saveNewTopic(String topicName) {
        List<String> newList = new ArrayList<>(topicNames);
        newList.add(topicName);
        int newIndex = newList.size() - 1;

        topicsRef.setValue(newList).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                Toast.makeText(this, "Could not save the topic", Toast.LENGTH_LONG).show();
                return;
            }
            topicNames = newList;
            rebuildList();
            openTopic(newIndex, topicName);
        });
    }

    private void setCheckingTopic(boolean checking) {
        btnAddTopic.setEnabled(!checking);
        edtCustomTopic.setEnabled(!checking);
        btnAddTopic.setText(checking ? "Checking..." : "Practise");
    }

    // ---------- Progress + ML levels ----------

    // Live: progress updates as soon as a quiz or a report is saved
    private void listenToHistory() {
        if (historyListener != null) {
            return;
        }

        historyListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                lastHistory = snapshot;
                rebuildList();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(StudyTopicsActivity.this,
                        "Could not load your progress: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        };
        historyRef.addValueEventListener(historyListener);
    }

    private void rebuildList() {
        List<TopicStats> stats = new ArrayList<>();
        for (int i = 0; i < topicNames.size(); i++) {
            TopicStats topic = new TopicStats(i, topicNames.get(i));
            if (lastHistory != null) {
                // quizHistory/<uid>/<courseId>/t<index>/<attemptId>, oldest first (push ids)
                for (DataSnapshot attempt : lastHistory.child("t" + i).getChildren()) {
                    addAttempt(topic, attempt);
                }
            }
            stats.add(topic);
        }

        applyPredictions(stats);
        adapter.setTopics(stats);
        updateProgress(stats);
    }

    private void addAttempt(TopicStats topic, DataSnapshot attempt) {
        Long takenAt = attempt.child("takenAt").getValue(Long.class);
        List<Boolean> counted = new ArrayList<>();

        DataSnapshot results = attempt.child("results");
        if (results.exists()) {
            // US-30: one entry per question; accepted reports don't count
            for (DataSnapshot r : results.getChildren()) {
                Boolean correct = r.child("correct").getValue(Boolean.class);
                Boolean reported = r.child("reported").getValue(Boolean.class);
                if (correct != null && !Boolean.TRUE.equals(reported)) {
                    counted.add(correct);
                }
            }
        } else {
            // Older quizzes (before US-30) only have score / total
            Integer score = attempt.child("score").getValue(Integer.class);
            Integer total = attempt.child("total").getValue(Integer.class);
            if (score == null || total == null) {
                return;
            }
            for (int k = 0; k < total; k++) {
                counted.add(k < score);
            }
        }

        topic.addAttempt(counted, takenAt != null ? takenAt : 0L);
    }

    // US-30: run the ML model on every topic with at least 2 quizzes
    private void applyPredictions(List<TopicStats> stats) {
        if (predictor == null) {
            return;
        }
        for (TopicStats topic : stats) {
            if (topic.hasEnoughData()) {
                topic.setPrediction(predictor.predict(topic));
            }
        }
    }

    private void updateProgress(List<TopicStats> stats) {
        int practised = 0;
        int withLevel = 0;
        List<String> needPractice = new ArrayList<>();
        for (TopicStats t : stats) {
            if (t.isPractised()) {
                practised++;
            }
            if (t.getPrediction() != null) {
                withLevel++;
            }
            if (t.needsPractice()) {
                needPractice.add(t.getName());
            }
        }

        txtProgress.setText("Practised " + practised + " of " + stats.size() + " topics");

        if (practised == 0) {
            txtInfo.setText("Pick a topic below, or type your own. After "
                    + TopicStats.MIN_QUIZZES_FOR_LEVEL + " quizzes on a topic, you'll see your level.");
        } else if (predictor == null) {
            txtInfo.setText("Levels are not available right now.");
        } else if (!needPractice.isEmpty()) {
            txtInfo.setText("Practise next: " + String.join(", ", needPractice));
        } else if (withLevel == 0) {
            txtInfo.setText("Take " + TopicStats.MIN_QUIZZES_FOR_LEVEL
                    + " quizzes on a topic to see your level.");
        } else {
            txtInfo.setText("No topics need practice right now. Keep it up!");
        }
    }

    // ---------- Navigation ----------

    @Override
    public void onTopicClick(TopicStats topic) {
        openTopic(topic.getIndex(), topic.getName());
    }

    private void openTopic(int index, String name) {
        Intent intent = new Intent(this, AiStudyActivity.class);
        intent.putExtra(Course.EXTRA_COURSE_ID, courseId);
        intent.putExtra(EXTRA_TOPIC_INDEX, index);
        intent.putExtra(EXTRA_TOPIC_NAME, name);
        startActivity(intent);
    }

    private void showStatus(String message, boolean loading) {
        txtStatus.setVisibility(View.VISIBLE);
        txtStatus.setText(message);
        progressTopics.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRetry.setVisibility(View.GONE);
        recyclerTopics.setVisibility(View.GONE);
        layoutCustomTopic.setVisibility(View.GONE);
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
        if (predictor != null) {
            predictor.close();
        }
        super.onDestroy();
    }
}