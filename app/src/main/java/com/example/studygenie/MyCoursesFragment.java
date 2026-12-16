
package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MyCoursesFragment extends Fragment
        implements TeacherCourseAdapter.OnCourseActionListener {

    private RecyclerView recyclerCourses;
    private LinearLayout layoutEmpty;
    private LinearLayout layoutError;
    private ProgressBar progressCourses;
    private ProgressBar progressDelete;
    private TextView txtCoursesError;
    private Button btnRetryCourses;

    private TeacherCourseAdapter adapter;

    private Query myCoursesQuery;
    private ValueEventListener coursesListener;

    // Stores course IDs currently being deleted to prevent duplicate delete requests.
    private final Set<String> deletingCourseIds = new HashSet<>();

    public MyCoursesFragment() {
        super(R.layout.fragment_my_courses);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        // Connect Java variables to the XML views.
        recyclerCourses = view.findViewById(R.id.recyclerMyCourses);
        layoutEmpty = view.findViewById(R.id.layoutMyCoursesEmpty);
        layoutError = view.findViewById(R.id.layoutMyCoursesError);
        progressCourses = view.findViewById(R.id.progressMyCourses);
        progressDelete = view.findViewById(R.id.progressDeleteCourse);
        txtCoursesError = view.findViewById(R.id.txtMyCoursesError);
        btnRetryCourses = view.findViewById(R.id.btnRetryMyCourses);

        // Configure the RecyclerView and its existing adapter.
        adapter = new TeacherCourseAdapter(this);
        recyclerCourses.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );
        recyclerCourses.setAdapter(adapter);

        // Retry button allows the teacher to request the course list again.
        btnRetryCourses.setOnClickListener(v -> loadCourses());

        // Start loading the current teacher's courses.
        loadCourses();
    }

    // Loads courses belonging only to the currently authenticated teacher.
    private void loadCourses() {

        if (!isAdded() || getView() == null) {
            return;
        }

        // Remove the previous listener before retrying to avoid duplicate listeners.
        if (myCoursesQuery != null && coursesListener != null) {
            myCoursesQuery.removeEventListener(coursesListener);
            coursesListener = null;
        }

        // Check whether a teacher is currently signed in.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            showError("Please log in again to view your courses.");
            return;
        }

        // Display loading state while Firebase retrieves the teacher's courses.
        showLoading();

        // Query only courses created by the current teacher.
        myCoursesQuery = FirebaseDatabase.getInstance()
                .getReference("courses")
                .orderByChild("teacherId")
                .equalTo(user.getUid());

        // Listen for course additions, updates and deletions in real time.
        coursesListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                // Ensure the fragment view still exists before updating its UI.
                if (!isAdded() || getView() == null) {
                    return;
                }

                List<Course> courses = new ArrayList<>();

                // Convert Firebase records into Course objects.
                for (DataSnapshot child : snapshot.getChildren()) {

                    Course course = child.getValue(Course.class);

                    if (course != null) {
                        course.setCourseId(child.getKey());
                        courses.add(course);
                    }
                }

                // Sort courses by creation date, newest first.
                courses.sort((a, b) -> Long.compare(
                        b.getCreatedAt() != null ? b.getCreatedAt() : 0L,
                        a.getCreatedAt() != null ? a.getCreatedAt() : 0L
                ));

                // Display the updated course list or the empty state.
                showCourses(courses);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                // Ignore callbacks if the fragment view has already been destroyed.
                if (!isAdded() || getView() == null) {
                    return;
                }

                // Display an error message and allow the teacher to retry.
                showError("Could not load courses. Please try again.");
            }
        };

        // Attach the listener to Firebase.
        myCoursesQuery.addValueEventListener(coursesListener);
    }

    // Displays the loading state and hides other screen states.
    private void showLoading() {

        progressCourses.setVisibility(View.VISIBLE);
        recyclerCourses.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
    }

    // Displays the courses or the empty state after Firebase responds.
    private void showCourses(List<Course> courses) {

        progressCourses.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);

        // Update the existing adapter with the latest Firebase data.
        adapter.setCourses(courses);

        boolean empty = courses.isEmpty();

        // Show the empty message when the teacher has no courses.
        layoutEmpty.setVisibility(
                empty ? View.VISIBLE : View.GONE
        );

        // Show the RecyclerView only when courses are available.
        recyclerCourses.setVisibility(
                empty ? View.GONE : View.VISIBLE
        );
    }

    // Displays an error message instead of incorrectly showing an empty list.
    private void showError(String message) {

        progressCourses.setVisibility(View.GONE);
        recyclerCourses.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);

        layoutError.setVisibility(View.VISIBLE);
        txtCoursesError.setText(message);
    }

    // US-09: Open the existing course editing screen.
    @Override
    public void onEdit(Course course) {

        // Prevent navigation if the fragment or course information is unavailable.
        if (!isAdded() || course == null || course.getCourseId() == null) {
            return;
        }

        Intent intent = new Intent(
                requireContext(),
                CreateCourseActivity.class
        );

        intent.putExtra(
                Course.EXTRA_COURSE_ID,
                course.getCourseId()
        );

        startActivity(intent);
    }

    // US-10: Ask for confirmation before deleting a course.
    @Override
    public void onDelete(Course course) {

        if (!isAdded() || course == null || course.getCourseId() == null) {
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setTitle("Delete course")
                .setMessage(
                        "Delete \"" + course.getTitle() +
                                "\"? Students will no longer see it. This can't be undone."
                )
                .setPositiveButton(
                        "Delete",
                        (dialog, which) -> deleteCourse(course)
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    // US-10: Delete the selected course from Firebase.
    private void deleteCourse(Course course) {

        if (course == null || course.getCourseId() == null) {
            return;
        }

        String courseId = course.getCourseId();

        // Prevent multiple deletion requests for the same course.
        if (!deletingCourseIds.add(courseId)) {
            return;
        }

        // Show separate deletion progress without hiding the course list.
        if (getView() != null) {
            progressDelete.setVisibility(View.VISIBLE);
        }

        FirebaseDatabase.getInstance()
                .getReference("courses")
                .child(courseId)
                .removeValue()
                .addOnCompleteListener(task -> {

                    // Always clear the deletion lock when Firebase responds.
                    deletingCourseIds.remove(courseId);

                    // Do not access views if the fragment has been detached.
                    if (!isAdded() || getView() == null) {
                        return;
                    }

                    // Hide the deletion progress indicator.
                    progressDelete.setVisibility(View.GONE);

                    if (task.isSuccessful()) {

                        // The live Firebase listener automatically removes the deleted card.
                        Toast.makeText(
                                requireContext(),
                                "Course deleted successfully",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {

                        // Display the Firebase error when deletion fails.
                        String message = task.getException() != null
                                ? task.getException().getMessage()
                                : "Unknown error";

                        Toast.makeText(
                                requireContext(),
                                "Could not delete course: " + message,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {

        // Remove the Firebase listener to prevent updates to a destroyed screen.
        if (myCoursesQuery != null && coursesListener != null) {
            myCoursesQuery.removeEventListener(coursesListener);
        }

        // Clear listener and view references when the fragment view is destroyed.
        coursesListener = null;
        recyclerCourses = null;
        layoutEmpty = null;
        layoutError = null;
        progressCourses = null;
        progressDelete = null;
        txtCoursesError = null;
        btnRetryCourses = null;
        adapter = null;

        super.onDestroyView();
    }
}
