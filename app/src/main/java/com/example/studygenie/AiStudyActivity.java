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
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * US-29: AI summary + quiz for ONE topic of a purchased course.
 * US-30:
 * - 10 questions at the course level (AI-checked for topic and correctness).
 * - Every answer is saved in quizHistory/<uid>/<courseId>/t<index>/<attemptId>/results,
 *   so the ML model can use the student's last 5 answers.
 * - Report button on WRONG answers only, max 2 per quiz. The AI solves the question
 *   again; if the report is accepted, that question no longer counts.
 * - Daily limit of quizzes per student (quizUsage/<uid>/<date>), to protect the AI quota.
 */
public class AiStudyActivity extends AppCompatActivity {

    private static final int MAX_PREVIOUS_QUESTIONS = 20; // sent to the AI as "don't repeat these"
    public static final int MAX_REPORTS_PER_QUIZ = 2;
    public static final int DAILY_QUIZ_LIMIT = 15;

    private static final String REPORT_TEXT = "\u2691 Report this question";
    private static final String[] REPORT_REASONS = {
            "The correct answer is wrong",
            "It's not about this topic"
    };

    private TextView txtCourseTitle, txtTopic, txtSummary, txtScore, txtLimit;
    private View layoutResult;
    private LinearLayout layoutQuestions;
    private Button btnGenerate, btnSubmitQuiz;
    private ProgressBar progressAi;

    private String courseId;
    private int topicIndex;
    private String topicName;
    private Course course;

    private DatabaseReference topicHistoryRef;
    private DatabaseReference usageRef;   // quizUsage/<uid>/<today>
    private DatabaseReference attemptRef; // the saved attempt of the current quiz

    // Current quiz
    private final List<QuizQuestion> questions = new ArrayList<>();
    private final List<RadioGroup> answerGroups = new ArrayList<>();
    private final List<QuestionResult> results = new ArrayList<>();
    private final List<Button> reportButtons = new ArrayList<>();
    private final List<TextView> reportFeedback = new ArrayList<>();
    private int reportsUsed = 0;
    private int quizNumber = 0; // ignores late AI answers about an older quiz

    // Every question this student has seen on this topic (saved + this session)
    private final List<String> askedQuestions = new ArrayList<>();

    /** The student's answer to one question. */
    private static class QuestionResult {
        final boolean correct;
        boolean reported = false;   // report accepted: doesn't count any more
        boolean reportSent = false; // a report was sent (accepted or not)

        QuestionResult(boolean correct) {
            this.correct = correct;
        }
    }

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
        txtLimit = findViewById(R.id.txtAiLimit);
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

        FirebaseDatabase db = FirebaseDatabase.getInstance();
        topicHistoryRef = db.getReference("quizHistory")
                .child(user.getUid())
                .child(courseId)
                .child("t" + topicIndex);
        usageRef = db.getReference("quizUsage")
                .child(user.getUid())
                .child(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));

        btnGenerate.setEnabled(false);
        btnGenerate.setOnClickListener(v -> generate());
        btnSubmitQuiz.setOnClickListener(v -> submitQuiz());

        loadCourse();
        loadUsage();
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

    // ---------- Daily limit ----------

    private void loadUsage() {
        usageRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                showUsage(snapshot.getValue(Integer.class));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                txtLimit.setVisibility(View.GONE);
            }
        });
    }

    private void showUsage(@Nullable Integer used) {
        int left = Math.max(0, DAILY_QUIZ_LIMIT - (used == null ? 0 : used));
        txtLimit.setVisibility(View.VISIBLE);
        txtLimit.setText(left + " of " + DAILY_QUIZ_LIMIT + " quizzes left today");
    }

    // +1 quiz today (transaction = safe even if two quizzes finish at the same time)
    private void countQuiz() {
        usageRef.runTransaction(new Transaction.Handler() {
            @NonNull
            @Override
            public Transaction.Result doTransaction(@NonNull MutableData data) {
                Integer used = data.getValue(Integer.class);
                data.setValue(used == null ? 1 : used + 1);
                return Transaction.success(data);
            }

            @Override
            public void onComplete(@Nullable DatabaseError error, boolean committed,
                                   @Nullable DataSnapshot snapshot) {
                if (committed && snapshot != null) {
                    showUsage(snapshot.getValue(Integer.class));
                }
            }
        });
    }

    // ---------- Generate ----------

    private void generate() {
        if (course == null) {
            return;
        }
        setLoading(true);

        // Check today's limit first
        usageRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Integer used = snapshot.getValue(Integer.class);
                if (used != null && used >= DAILY_QUIZ_LIMIT) {
                    setLoading(false);
                    showUsage(used);
                    new AlertDialog.Builder(AiStudyActivity.this)
                            .setTitle("Daily limit reached")
                            .setMessage("You've taken " + DAILY_QUIZ_LIMIT
                                    + " quizzes today. Come back tomorrow for more practice!")
                            .setPositiveButton("OK", null)
                            .show();
                } else {
                    askAiForQuiz();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                setLoading(false);
                Toast.makeText(AiStudyActivity.this,
                        "Could not check your daily limit: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void askAiForQuiz() {
        AiStudyHelper.generateQuiz(this, course, topicName, recentQuestions(),
                new AiStudyHelper.QuizCallback() {
                    @Override
                    public void onSuccess(String summary, List<QuizQuestion> newQuestions) {
                        setLoading(false);
                        countQuiz();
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
        quizNumber++;
        attemptRef = null;
        reportsUsed = 0;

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
        results.clear();
        reportButtons.clear();
        reportFeedback.clear();
        layoutQuestions.removeAllViews();

        float density = getResources().getDisplayMetrics().density;

        // Per question: text + 4 radio buttons + (after submit) report button / AI feedback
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

            MaterialButton btnReport = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnReport.setText(REPORT_TEXT);
            btnReport.setAllCaps(false);
            btnReport.setTextColor(Color.parseColor("#B45309"));
            btnReport.setVisibility(View.GONE);
            final int index = i;
            btnReport.setOnClickListener(v -> onReportClicked(index));
            layoutQuestions.addView(btnReport);
            reportButtons.add(btnReport);

            TextView feedback = new TextView(this);
            feedback.setTextSize(14);
            feedback.setPadding(0, (int) (4 * density), 0, (int) (4 * density));
            feedback.setVisibility(View.GONE);
            layoutQuestions.addView(feedback);
            reportFeedback.add(feedback);
        }

        btnSubmitQuiz.setVisibility(View.VISIBLE);
        btnSubmitQuiz.setEnabled(true);
    }

    // ---------- Submit ----------

    private void submitQuiz() {
        // Every question needs an answer
        for (RadioGroup group : answerGroups) {
            if (group.getCheckedRadioButtonId() == View.NO_ID) {
                Toast.makeText(this, "Please answer all questions", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        results.clear();
        for (int i = 0; i < questions.size(); i++) {
            RadioGroup group = answerGroups.get(i);
            int correct = questions.get(i).getAnswerIndex();

            RadioButton chosen = group.findViewById(group.getCheckedRadioButtonId());
            int chosenIndex = (int) chosen.getTag();
            results.add(new QuestionResult(chosenIndex == correct));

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

        btnSubmitQuiz.setEnabled(false);
        updateScoreText();
        updateReportButtons();
        saveAttempt();
    }

    // quizHistory/<uid>/<courseId>/t<index>/<attemptId>
    private void saveAttempt() {
        List<String> questionTexts = new ArrayList<>();
        for (QuizQuestion q : questions) {
            questionTexts.add(q.getQuestion());
        }

        List<Map<String, Object>> resultList = new ArrayList<>();
        int score = 0;
        for (QuestionResult r : results) {
            Map<String, Object> item = new HashMap<>();
            item.put("correct", r.correct);
            item.put("reported", false);
            resultList.add(item);
            if (r.correct) {
                score++;
            }
        }

        Map<String, Object> attempt = new HashMap<>();
        attempt.put("topic", topicName);
        attempt.put("score", score);
        attempt.put("total", questions.size());
        attempt.put("questions", questionTexts);
        attempt.put("results", resultList);
        attempt.put("takenAt", ServerValue.TIMESTAMP);

        DatabaseReference ref = topicHistoryRef.push();
        attemptRef = ref;
        ref.setValue(attempt).addOnCompleteListener(task -> Toast.makeText(this,
                task.isSuccessful() ? "Result saved" : "Result not saved",
                Toast.LENGTH_SHORT).show());
    }

    // Score without accepted reports
    private void updateScoreText() {
        int counted = 0;
        int correct = 0;
        int removed = 0;
        for (QuestionResult r : results) {
            if (r.reported) {
                removed++;
            } else {
                counted++;
                if (r.correct) {
                    correct++;
                }
            }
        }

        String text = "Your score: " + correct + " / " + counted;
        if (removed > 0) {
            text += "\n(" + removed + " reported " + (removed == 1 ? "question" : "questions")
                    + " removed)";
        }
        txtScore.setVisibility(View.VISIBLE);
        txtScore.setText(text);
    }

    // ---------- Report ----------

    // Report buttons only on wrong answers, and only while reports are left
    private void updateReportButtons() {
        for (int i = 0; i < results.size(); i++) {
            QuestionResult r = results.get(i);
            if (r.correct || r.reportSent) {
                if (!r.reportSent) {
                    reportButtons.get(i).setVisibility(View.GONE);
                }
                continue;
            }
            reportButtons.get(i).setVisibility(
                    reportsUsed < MAX_REPORTS_PER_QUIZ ? View.VISIBLE : View.GONE);
        }
    }

    private void onReportClicked(int index) {
        if (attemptRef == null) {
            Toast.makeText(this, "Please wait, saving your result...", Toast.LENGTH_SHORT).show();
            return;
        }
        if (reportsUsed >= MAX_REPORTS_PER_QUIZ) {
            Toast.makeText(this, "You can report up to " + MAX_REPORTS_PER_QUIZ
                    + " questions per quiz", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Report question " + (index + 1))
                .setItems(REPORT_REASONS, (dialog, which) -> sendReport(index, which == 1))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void sendReport(int index, boolean offTopic) {
        final int myQuiz = quizNumber;
        final DatabaseReference myAttempt = attemptRef;
        QuestionResult result = results.get(index);
        Button button = reportButtons.get(index);

        result.reportSent = true;
        reportsUsed++;
        button.setEnabled(false);
        button.setText("AI is checking...");
        updateReportButtons();

        AiStudyHelper.verifyQuestion(this, course, topicName, questions.get(index), offTopic,
                new AiStudyHelper.VerifyCallback() {
                    @Override
                    public void onResult(boolean accepted, String explanation) {
                        saveReport(myAttempt, index, offTopic, accepted, explanation);
                        if (myQuiz != quizNumber) {
                            return; // the student already started a new quiz
                        }

                        result.reported = accepted;
                        button.setVisibility(View.GONE);

                        TextView feedback = reportFeedback.get(index);
                        feedback.setVisibility(View.VISIBLE);
                        String why = explanation.isEmpty() ? "" : "\n" + explanation;
                        if (accepted) {
                            feedback.setText("\u2713 Report accepted: this question no longer counts." + why);
                            feedback.setTextColor(Color.parseColor("#059669"));
                        } else {
                            feedback.setText("\u2717 We checked this question and it looks correct, "
                                    + "so it still counts." + why);
                            feedback.setTextColor(Color.parseColor("#B45309"));
                        }
                        updateScoreText();
                    }

                    @Override
                    public void onError(String message) {
                        if (myQuiz != quizNumber) {
                            return;
                        }
                        // Not checked: give the report back
                        result.reportSent = false;
                        reportsUsed--;
                        button.setEnabled(true);
                        button.setText(REPORT_TEXT);
                        updateReportButtons();
                        Toast.makeText(AiStudyActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    // Saved with the attempt, so a teacher could review reports later
    private void saveReport(DatabaseReference attempt, int index, boolean offTopic,
                            boolean accepted, String explanation) {
        if (attempt == null) {
            return;
        }
        Map<String, Object> update = new HashMap<>();
        update.put("reported", accepted);
        update.put("reportReason", offTopic ? "off-topic" : "wrong-answer");
        update.put("reportStatus", accepted ? "accepted" : "rejected");
        update.put("reportExplanation", explanation);
        attempt.child("results").child(String.valueOf(index)).updateChildren(update);
    }

    // ---------- Shared ----------

    private void setLoading(boolean loading) {
        progressAi.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnGenerate.setEnabled(!loading);
        if (loading) {
            btnGenerate.setText("AI is writing your quiz...");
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