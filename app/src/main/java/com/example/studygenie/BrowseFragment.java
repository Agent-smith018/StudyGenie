package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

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

/**
 * US-12: Student browses ALL courses. The list is live, so a course a
 * Teacher adds appears without restarting the app.
 * US-14: Tapping a course opens CourseDetailsActivity.
 */
public class BrowseFragment extends Fragment
        implements StudentCourseAdapter.OnCourseClickListener {

    private RecyclerView recyclerBrowse;
    private LinearLayout layoutEmpty;
    private ProgressBar progressBrowse;
    private StudentCourseAdapter adapter;

    private DatabaseReference coursesRef;
    private ValueEventListener coursesListener;

    public BrowseFragment() {
        super(R.layout.fragment_browse);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerBrowse = view.findViewById(R.id.recyclerBrowse);
        layoutEmpty = view.findViewById(R.id.layoutBrowseEmpty);
        progressBrowse = view.findViewById(R.id.progressBrowse);

        adapter = new StudentCourseAdapter(this);
        recyclerBrowse.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerBrowse.setAdapter(adapter);

        coursesRef = FirebaseDatabase.getInstance().getReference("courses");

        coursesListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Course> courses = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Course course = child.getValue(Course.class);
                    if (course != null) {
                        course.setCourseId(child.getKey());
                        courses.add(course);
                    }
                }

                // Newest first
                courses.sort((a, b) -> Long.compare(
                        b.getCreatedAt() != null ? b.getCreatedAt() : 0L,
                        a.getCreatedAt() != null ? a.getCreatedAt() : 0L));

                showCourses(courses);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progressBrowse.setVisibility(View.GONE);
                if (isAdded()) {
                    Toast.makeText(requireContext(),
                            "Could not load courses: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                }
            }
        };

        progressBrowse.setVisibility(View.VISIBLE);
        // Live listener: new, edited and deleted courses update by themselves
        coursesRef.addValueEventListener(coursesListener);
    }

    private void showCourses(List<Course> courses) {
        progressBrowse.setVisibility(View.GONE);
        adapter.setCourses(courses);

        boolean empty = courses.isEmpty();
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerBrowse.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    // US-14: open the course details screen
    @Override
    public void onCourseClick(Course course) {
        Intent intent = new Intent(requireContext(), CourseDetailsActivity.class);
        intent.putExtra(Course.EXTRA_COURSE_ID, course.getCourseId());
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        if (coursesRef != null && coursesListener != null) {
            coursesRef.removeEventListener(coursesListener);
        }
        super.onDestroyView();
    }
}