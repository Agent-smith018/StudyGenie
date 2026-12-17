package com.example.studygenie;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * US-21: "My Learning" tab - every course the student bought.
 * - Live list from enrollments/<uid> (written by the backend after payment),
 *   then each course from courses/<courseId>.
 * - Open course = the teacher's content link; Study with AI = topics + quizzes (US-29/30).
 * - Works with both enrollment formats: true (older) and {enrolledAt, orderId, ...}.
 */
public class MyLearningFragment extends Fragment
        implements MyLearningAdapter.OnLearningActionListener {

    private RecyclerView recyclerLearning;
    private LinearLayout layoutEmpty, layoutError;
    private ProgressBar progressLearning;
    private TextView txtError, txtSummary;
    private Button btnRetry, btnBrowse;

    private MyLearningAdapter adapter;

    private DatabaseReference enrollmentsRef;
    private ValueEventListener enrollmentsListener;
    private int loadRound = 0; // ignores old answers if enrollments change while loading

    public MyLearningFragment() {
        super(R.layout.fragment_my_learning);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerLearning = view.findViewById(R.id.recyclerMyLearning);
        layoutEmpty = view.findViewById(R.id.layoutMyLearningEmpty);
        layoutError = view.findViewById(R.id.layoutMyLearningError);
        progressLearning = view.findViewById(R.id.progressMyLearning);
        txtError = view.findViewById(R.id.txtMyLearningError);
        txtSummary = view.findViewById(R.id.txtMyLearningSummary);
        btnRetry = view.findViewById(R.id.btnRetryMyLearning);
        btnBrowse = view.findViewById(R.id.btnMyLearningBrowse);

        adapter = new MyLearningAdapter(this);
        recyclerLearning.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerLearning.setAdapter(adapter);

        btnRetry.setOnClickListener(v -> loadEnrollments());
        btnBrowse.setOnClickListener(v -> goToBrowse());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            showError("Please log in again to see your courses.");
            return;
        }

        enrollmentsRef = FirebaseDatabase.getInstance()
                .getReference("enrollments")
                .child(user.getUid());

        loadEnrollments();
    }

    // Live: a new purchase appears here automatically
    private void loadEnrollments() {
        if (enrollmentsRef == null) {
            return;
        }
        if (enrollmentsListener != null) {
            enrollmentsRef.removeEventListener(enrollmentsListener);
        }

        showLoading();

        enrollmentsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded() || getView() == null) {
                    return;
                }

                // courseId -> purchase time (0 if unknown)
                Map<String, Long> enrolled = new HashMap<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Object value = child.getValue();
                    if (Boolean.TRUE.equals(value)) {
                        enrolled.put(child.getKey(), 0L);
                    } else if (value instanceof Map) {
                        Long enrolledAt = child.child("enrolledAt").getValue(Long.class);
                        enrolled.put(child.getKey(), enrolledAt != null ? enrolledAt : 0L);
                    }
                }
                loadCourses(enrolled);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (isAdded() && getView() != null) {
                    showError("Could not load your courses. Please try again.");
                }
            }
        };
        enrollmentsRef.addValueEventListener(enrollmentsListener);
    }

    // Read every purchased course once, then show them all together
    private void loadCourses(Map<String, Long> enrolled) {
        final int round = ++loadRound;

        if (enrolled.isEmpty()) {
            showEntries(new ArrayList<>(), 0);
            return;
        }

        List<MyLearningEntry> entries = new ArrayList<>();
        int[] pending = {enrolled.size()};
        int[] removed = {0};

        for (Map.Entry<String, Long> e : enrolled.entrySet()) {
            FirebaseDatabase.getInstance().getReference("courses").child(e.getKey())
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            Course course = snapshot.getValue(Course.class);
                            if (course != null) {
                                course.setCourseId(snapshot.getKey());
                                entries.add(new MyLearningEntry(course, e.getValue()));
                            } else {
                                removed[0]++; // the teacher deleted this course
                            }
                            finishOne();
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            removed[0]++;
                            finishOne();
                        }

                        private void finishOne() {
                            pending[0]--;
                            if (pending[0] == 0 && round == loadRound && isAdded() && getView() != null) {
                                // Most recent purchases first
                                entries.sort((a, b) -> Long.compare(b.getEnrolledAt(), a.getEnrolledAt()));
                                showEntries(entries, removed[0]);
                            }
                        }
                    });
        }
    }

    // ---------- Actions ----------

    @Override
    public void onOpenContent(Course course) {
        String url = course.getContentUrl() != null ? course.getContentUrl().trim() : "";
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "This course has no content link yet", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(requireContext(), "No app found to open this link", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onStudyWithAi(Course course) {
        Intent intent = new Intent(requireContext(), StudyTopicsActivity.class);
        intent.putExtra(Course.EXTRA_COURSE_ID, course.getCourseId());
        startActivity(intent);
    }

    @Override
    public void onShowDetails(Course course) {
        Intent intent = new Intent(requireContext(), CourseDetailsActivity.class);
        intent.putExtra(Course.EXTRA_COURSE_ID, course.getCourseId());
        startActivity(intent);
    }

    // Empty state button: switch to the Browse tab
    private void goToBrowse() {
        BottomNavigationView nav = requireActivity().findViewById(R.id.bottomNavStudent);
        if (nav != null) {
            nav.setSelectedItemId(R.id.nav_browse);
        }
    }

    // ---------- Screen states ----------

    private void showLoading() {
        progressLearning.setVisibility(View.VISIBLE);
        recyclerLearning.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
    }

    private void showEntries(List<MyLearningEntry> entries, int removedCount) {
        progressLearning.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);

        adapter.setEntries(entries);

        boolean empty = entries.isEmpty();
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerLearning.setVisibility(empty ? View.GONE : View.VISIBLE);

        String summary = entries.size() + (entries.size() == 1 ? " course" : " courses");
        if (removedCount > 0) {
            summary += "  \u2022  " + removedCount + " no longer available";
        }
        txtSummary.setText(empty ? "Courses you buy will appear here" : summary);
    }

    private void showError(String message) {
        progressLearning.setVisibility(View.GONE);
        recyclerLearning.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        txtError.setText(message);
        layoutError.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        if (enrollmentsRef != null && enrollmentsListener != null) {
            enrollmentsRef.removeEventListener(enrollmentsListener);
        }
        enrollmentsListener = null;
        loadRound++; // any course reads still running are ignored

        recyclerLearning = null;
        layoutEmpty = null;
        layoutError = null;
        progressLearning = null;
        txtError = null;
        txtSummary = null;
        btnRetry = null;
        btnBrowse = null;
        adapter = null;

        super.onDestroyView();
    }
}