
package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class BrowseFragment extends Fragment
        implements StudentCourseAdapter.OnCourseClickListener {

    private RecyclerView recyclerBrowse;
    private LinearLayout layoutEmpty;
    private LinearLayout layoutError;
    private ProgressBar progressBrowse;
    private TextView txtBrowseError;
    private Button btnRetryBrowse;

    private StudentCourseAdapter adapter;

    private DatabaseReference coursesRef;
    private ValueEventListener coursesListener;

    public BrowseFragment() {
        super(R.layout.fragment_browse);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        recyclerBrowse = view.findViewById(R.id.recyclerBrowse);
        layoutEmpty = view.findViewById(R.id.layoutBrowseEmpty);
        layoutError = view.findViewById(R.id.layoutBrowseError);
        progressBrowse = view.findViewById(R.id.progressBrowse);
        txtBrowseError = view.findViewById(R.id.txtBrowseError);
        btnRetryBrowse = view.findViewById(R.id.btnRetryBrowse);

        adapter = new StudentCourseAdapter(this);

        recyclerBrowse.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );
        recyclerBrowse.setAdapter(adapter);

        coursesRef = FirebaseDatabase.getInstance()
                .getReference("courses");

        btnRetryBrowse.setOnClickListener(v -> loadCourses());

        loadCourses();
    }

    private void loadCourses() {

        if (!isAdded() || getView() == null || coursesRef == null) {
            return;
        }

        // Remove any previous listener before retrying.
        if (coursesListener != null) {
            coursesRef.removeEventListener(coursesListener);
            coursesListener = null;
        }

        showLoading();

        coursesListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!isAdded() || getView() == null) {
                    return;
                }

                List<Course> courses = new ArrayList<>();

                for (DataSnapshot child : snapshot.getChildren()) {

                    Course course = child.getValue(Course.class);

                    if (course != null) {
                        course.setCourseId(child.getKey());
                        courses.add(course);
                    }
                }

                // Newest courses first.
                courses.sort((a, b) -> Long.compare(
                        b.getCreatedAt() != null ? b.getCreatedAt() : 0L,
                        a.getCreatedAt() != null ? a.getCreatedAt() : 0L
                ));

                showCourses(courses);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                if (!isAdded() || getView() == null) {
                    return;
                }

                showError("Could not load courses. Please try again.");
            }
        };

        // Live updates: new, edited and deleted courses appear automatically.
        coursesRef.addValueEventListener(coursesListener);
    }

    private void showLoading() {

        progressBrowse.setVisibility(View.VISIBLE);
        recyclerBrowse.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
    }

    private void showCourses(List<Course> courses) {

        progressBrowse.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);

        adapter.setCourses(courses);

        boolean empty = courses.isEmpty();

        layoutEmpty.setVisibility(
                empty ? View.VISIBLE : View.GONE
        );

        recyclerBrowse.setVisibility(
                empty ? View.GONE : View.VISIBLE
        );
    }

    private void showError(String message) {

        progressBrowse.setVisibility(View.GONE);
        recyclerBrowse.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);

        layoutError.setVisibility(View.VISIBLE);
        txtBrowseError.setText(message);
    }

    // US-14: Open course details.
    @Override
    public void onCourseClick(Course course) {

        if (!isAdded() || course == null || course.getCourseId() == null) {
            return;
        }

        Intent intent = new Intent(
                requireContext(),
                CourseDetailsActivity.class
        );

        intent.putExtra(
                Course.EXTRA_COURSE_ID,
                course.getCourseId()
        );

        startActivity(intent);
    }

    @Override
    public void onDestroyView() {

        if (coursesRef != null && coursesListener != null) {
            coursesRef.removeEventListener(coursesListener);
        }

        coursesListener = null;
        recyclerBrowse = null;
        layoutEmpty = null;
        layoutError = null;
        progressBrowse = null;
        txtBrowseError = null;
        btnRetryBrowse = null;
        adapter = null;

        super.onDestroyView();
    }
}
