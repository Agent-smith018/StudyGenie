package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

/**
 * US-06: "My Courses" tab of the Teacher dashboard.
 * US-08: Live list of this teacher's courses from courses/ (teacherId == my uid).
 * US-10: Delete a course after confirmation.
 */
public class MyCoursesFragment extends Fragment
        implements TeacherCourseAdapter.OnCourseActionListener {

    private RecyclerView recyclerCourses;
    private LinearLayout layoutEmpty;
    private ProgressBar progressCourses;
    private TeacherCourseAdapter adapter;

    private Query myCoursesQuery;
    private ValueEventListener coursesListener;

    public MyCoursesFragment() {
        super(R.layout.fragment_my_courses);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        recyclerCourses = view.findViewById(R.id.recyclerMyCourses);
        layoutEmpty = view.findViewById(R.id.layoutMyCoursesEmpty);
        progressCourses = view.findViewById(R.id.progressMyCourses);

        adapter = new TeacherCourseAdapter(this);
        recyclerCourses.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerCourses.setAdapter(adapter);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        // Only courses created by this teacher
        myCoursesQuery = FirebaseDatabase.getInstance()
                .getReference("courses")
                .orderByChild("teacherId")
                .equalTo(user.getUid());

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
                progressCourses.setVisibility(View.GONE);
                if (isAdded()) {
                    Toast.makeText(requireContext(),
                            "Could not load courses: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                }
            }
        };

        progressCourses.setVisibility(View.VISIBLE);
        // Live listener: the list updates by itself when a course is added, edited or deleted
        myCoursesQuery.addValueEventListener(coursesListener);
    }

    private void showCourses(List<Course> courses) {
        progressCourses.setVisibility(View.GONE);
        adapter.setCourses(courses);

        boolean empty = courses.isEmpty();
        layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerCourses.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    // Edit is Smit's US-09. Until his form can load a course, opening it would
    // create a duplicate on Save, so just show a message for now.
    // When US-09 is ready, replace the Toast with:
    //   Intent intent = new Intent(requireContext(), CreateCourseActivity.class);
    //   intent.putExtra(Course.EXTRA_COURSE_ID, course.getCourseId());
    //   startActivity(intent);
    @Override
    public void onEdit(Course course) {
       Intent intent = new Intent(requireContext(), CreateCourseActivity.class);
       intent.putExtra(Course.EXTRA_COURSE_ID, course.getCourseId());
       startActivity(intent);
    }

    // US-10: ask first, then delete
    @Override
    public void onDelete(Course course) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete course")
                .setMessage("Delete \"" + course.getTitle() + "\"? Students will no longer see it. "
                        + "This can't be undone.")
                .setPositiveButton("Delete", (dialog, which) -> deleteCourse(course))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // US-10: remove courses/<courseId> from Firebase
    private void deleteCourse(Course course) {
        if (course.getCourseId() == null) {
            return;
        }

        FirebaseDatabase.getInstance()
                .getReference("courses")
                .child(course.getCourseId())
                .removeValue()
                .addOnCompleteListener(task -> {
                    if (!isAdded()) {
                        return;
                    }
                    if (task.isSuccessful()) {
                        // The live listener removes the card by itself
                        Toast.makeText(requireContext(), "Course deleted", Toast.LENGTH_SHORT).show();
                    } else {
                        String message = task.getException() != null
                                ? task.getException().getMessage()
                                : "Unknown error";
                        Toast.makeText(requireContext(), "Could not delete: " + message,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        // Stop listening when the tab is closed, so Firebase doesn't update a dead screen
        if (myCoursesQuery != null && coursesListener != null) {
            myCoursesQuery.removeEventListener(coursesListener);
        }
        super.onDestroyView();
    }
}