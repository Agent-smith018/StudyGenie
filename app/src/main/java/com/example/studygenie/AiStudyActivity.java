package com.example.studygenie;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * US-29: AI summary + quiz for ONE topic of a purchased course.
 * - Loads the questions this student already saw on this topic, so the AI writes new ones.
 * - Saves every attempt in quizHistory/<uid>/<courseId>/t<index>/<attemptId>
 *   (topic, score, total, date, questions). US-30 (ML) uses this history.
 */
public class AiStudyActivity extends AppCompatActivity {

    // How many past questions to send to the AI as "don't repeat these"
    private static final int MAX_PREVIOUS_QUESTIONS = 15;

    private TextView txtCourseTitle, txtTopic, txtSummary, txtScore;
    private View layoutResult;
    private LinearLayout layoutQuestions;
    private Button btnGenerate, btnSubmitQuiz;
    private ProgressBar progressAi;

    private String courseId;
    private int topicIndex;
    private String topicName;
    private Course course;

    private DatabaseReference topicHistoryRef;

    private final List<QuizQuestion> questions = new ArrayList<>();
    private final List<RadioGroup> answerGroups = new ArrayList<>();

    // Every question this student has seen on this topic (saved + this session)
    private final List<String> askedQuestions = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_study);

        MaterialToolbar toolbar = findViewById(R.id.toolbarAiStudy);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Study with AI");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        txtCourseTitle = findViewById(R.id.txtAiCourseTitle);
        txtTopic = findViewById(R.id.txtAiTopic);
        txtSummary = findViewById(R.id.txtAiSummary);
        txtScore = findViewById(R.id.txtAiScore);
        layoutResult = findViewById(R.id.layoutAiResult);
        layoutQuestions = findViewById(R.id.layoutAiQuestions);
        btnGenerate = findViewById(R.id.btnAiGenerate);
        btnSubmitQuiz = findViewById(R.id.btnAiSubmitQuiz);
        progressAi = findViewById(R.id.progressAi);

        courseId = getIntent().getStringExtra(Course.EXTRA_COURSE_ID);
        topicIndex = getIntent().getIntExtra(StudyTopicsActivity.EXTRA_TOPIC_INDEX, -1);
        topicName = getIntent().getStringExtra(StudyTopicsActivity.EXTRA_TOPIC_NAME);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (courseId == null || topicIndex < 0 || topicName == null || user == null) {
            Toast.makeText(this, "Topic not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        txtTopic.setText("Topic: " + topicName);
        topicHistoryRef = FirebaseDatabase.getInstance().getReference("quizHistory")
                .child(user.getUid())
                .child(courseId)
                .child("t" + topicIndex);

        btnGenerate.setEnabled(false);
        btnGenerate.setOnClickListener(v -> generate());
        btnSubmitQuiz.setOnClickListener(v -> submitQuiz());

        loadCourse();
    }

    private void loadCourse() {
        FirebaseDatabase.getInstance().getReference("courses").child(courseId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        course = snapshot.getValue(Course.class);
                        if (course == null) {
                            Toast.makeText(AiStudyActivity.this,
                                    "This course is no longer available", Toast.LENGTH_LONG).show();
                            finish();
                            return;
                        }
                        course.setCourseId(snapshot.getKey());
                        txtCourseTitle.setText(course.getTitle());
                        loadPreviousQuestions();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(AiStudyActivity.this,
                                "Could not load course: " + error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    // Questions from earlier quizzes on this topic (oldest first)
    private void loadPreviousQuestions() {
        topicHistoryRef.orderByChild("takenAt")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        askedQuestions.clear();
                        for (DataSnapshot attempt : snapshot.getChildren()) {
                            for (DataSnapshot q : attempt.child("questions").getChildren()) {
                                String text = q.getValue(String.class);
                                if (text != null) {
                                    askedQuestions.add(text);
                                }
                            }
                        }
                        btnGenerate.setEnabled(true);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        btnGenerate.setEnabled(true); // still works, just without the history
                    }
                });
    }

    // The most recent questions only, so the prompt stays short
    private List<String> recentQuestions() {
        int from = Math.max(0, askedQuestions.size() - MAX_PREVIOUS_QUESTIONS);
        return new ArrayList<>(askedQuestions.subList(from, askedQuestions.size()));
    }

    private void generate() {
        if (course == null) {
            return;
        }
        setLoading(true);

        AiStudyHelper.generateQuiz(this, course, topicName, recentQuestions(),
                new AiStudyHelper.QuizCallback() {
                    @Override
                    public void onSuccess(String summary, List<QuizQuestion> newQuestions) {
                        setLoading(false);
                        showResult(summary, newQuestions);
                    }

                    @Override
                    public void onError(String message) {
                        setLoading(false);
                        Toast.makeText(AiStudyActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showResult(String summary, List<QuizQuestion> newQuestions) {
        layoutResult.setVisibility(View.VISIBLE);
        txtSummary.setText(summary);
        txtScore.setVisibility(View.GONE);
        btnGenerate.setText("Generate new summary & quiz");

        questions.clear();
        questions.addAll(newQuestions);
        for (QuizQuestion q : newQuestions) {
            askedQuestions.add(q.getQuestion());
        }
        answerGroups.clear();
        layoutQuestions.removeAllViews();

        float density = getResources().getDisplayMetrics().density;

        // One question text + 4 radio buttons per question
        for (int i = 0; i < questions.size(); i++) {
            QuizQuestion q = questions.get(i);

            TextView txtQuestion = new TextView(this);
            txtQuestion.setText((i + 1) + ". " + q.getQuestion());
            txtQuestion.setTextColor(Color.parseColor("#111827"));
            txtQuestion.setTextSize(16);
            txtQuestion.setTypeface(null, Typeface.BOLD);
            txtQuestion.setPadding(0, (int) (18 * density), 0, (int) (6 * density));
            layoutQuestions.addView(txtQuestion);

            RadioGroup group = new RadioGroup(this);
            for (int j = 0; j < q.getOptions().size(); j++) {
                RadioButton option = new RadioButton(this);
                option.setId(View.generateViewId());
                option.setTag(j);
                option.setText(q.getOptions().get(j));
                option.setTextColor(Color.parseColor("#334155"));
                option.setButtonTintList(ColorStateList.valueOf(Color.parseColor("#059669")));
                group.addView(option);
            }
            layoutQuestions.addView(group);
            answerGroups.add(group);
        }

        btnSubmitQuiz.setVisibility(View.VISIBLE);
        btnSubmitQuiz.setEnabled(true);
    }

    private void submitQuiz() {
        // Every question needs an answer
        for (RadioGroup group : answerGroups) {
            if (group.getCheckedRadioButtonId() == View.NO_ID) {
                Toast.makeText(this, "Please answer all questions", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        int score = 0;
        for (int i = 0; i < questions.size(); i++) {
            RadioGroup group = answerGroups.get(i);
            int correct = questions.get(i).getAnswerIndex();

            RadioButton chosen = group.findViewById(group.getCheckedRadioButtonId());
            int chosenIndex = (int) chosen.getTag();
            if (chosenIndex == correct) {
                score++;
            }

            // Green = correct answer, red = wrong choice; lock the answers
            for (int j = 0; j < group.getChildCount(); j++) {
                RadioButton option = (RadioButton) group.getChildAt(j);
                option.setEnabled(false);
                if (j == correct) {
                    option.setTextColor(Color.parseColor("#059669"));
                    option.setTypeface(null, Typeface.BOLD);
                } else if (j == chosenIndex) {
                    option.setTextColor(Color.parseColor("#DC2626"));
                }
            }
        }

        txtScore.setVisibility(View.VISIBLE);
        txtScore.setText("Your score: " + score + " / " + questions.size());
        btnSubmitQuiz.setEnabled(false);

        saveAttempt(score, questions.size());
    }

    // quizHistory/<uid>/<courseId>/t<index>/<attemptId>
    private void saveAttempt(int score, int total) {
        List<String> questionTexts = new ArrayList<>();
        for (QuizQuestion q : questions) {
            questionTexts.add(q.getQuestion());
        }

        Map<String, Object> attempt = new HashMap<>();
        attempt.put("topic", topicName);
        attempt.put("score", score);
        attempt.put("total", total);
        attempt.put("questions", questionTexts);
        attempt.put("takenAt", ServerValue.TIMESTAMP);

        topicHistoryRef.push()
                .setValue(attempt)
                .addOnCompleteListener(task -> Toast.makeText(this,
                        task.isSuccessful() ? "Result saved" : "Result not saved",
                        Toast.LENGTH_SHORT).show());
    }

    private void setLoading(boolean loading) {
        progressAi.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnGenerate.setEnabled(!loading);
        if (loading) {
            btnGenerate.setText("AI is thinking...");
        } else if (layoutResult.getVisibility() == View.VISIBLE) {
            btnGenerate.setText("Generate new summary & quiz");
        } else {
            btnGenerate.setText("Generate summary & quiz");
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}