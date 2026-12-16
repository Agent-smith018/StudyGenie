
package com.example.studygenie;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class StudentProfileFragment extends Fragment {

    private EditText edtStudentName, edtStudentPhone;
    private TextView txtStudentEmail, txtStudentRole, txtCoursesOwned;
    private Button btnSaveStudentProfile, btnStudentProfileLogout;
    private Button btnRetryStudentProfile;

    // US-25: References for loading, error and profile content states.
    private ScrollView scrollStudentProfile;
    private ProgressBar progressStudentProfile;
    private LinearLayout layoutStudentProfileError;
    private TextView txtStudentProfileError;

    private DatabaseReference userReference;
    private DatabaseReference enrollmentReference;

    private String currentName = "";
    private String currentPhone = "";

    // US-25: Track whether both Firebase requests have completed successfully.
    private boolean profileLoaded = false;
    private boolean enrollmentsLoaded = false;

    // US-25: Track failed requests so the error state can be displayed.
    private boolean loadingFailed = false;

    // Prevent duplicate save operations.
    private boolean isSaving = false;

    public StudentProfileFragment() {
        super(R.layout.fragment_student_profile);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        // Connect the existing profile form views.
        scrollStudentProfile = view.findViewById(R.id.scrollStudentProfile);
        edtStudentName = view.findViewById(R.id.edtStudentName);
        edtStudentPhone = view.findViewById(R.id.edtStudentPhone);

        txtStudentEmail = view.findViewById(R.id.txtStudentEmail);
        txtStudentRole = view.findViewById(R.id.txtStudentRole);
        txtCoursesOwned = view.findViewById(R.id.txtCoursesOwned);

        btnSaveStudentProfile =
                view.findViewById(R.id.btnSaveStudentProfile);

        btnStudentProfileLogout =
                view.findViewById(R.id.btnStudentProfileLogout);

        // Connect the new US-25 loading and error views.
        progressStudentProfile =
                view.findViewById(R.id.progressStudentProfile);

        layoutStudentProfileError =
                view.findViewById(R.id.layoutStudentProfileError);

        txtStudentProfileError =
                view.findViewById(R.id.txtStudentProfileError);

        btnRetryStudentProfile =
                view.findViewById(R.id.btnRetryStudentProfile);

        // Preserve the existing logout functionality.
        btnStudentProfileLogout.setOnClickListener(
                v -> RoleRouter.confirmLogout(requireActivity())
        );

        // Allow the user to retry both Firebase requests.
        btnRetryStudentProfile.setOnClickListener(v -> loadStudentData());

        // Save profile changes when the user taps the button.
        btnSaveStudentProfile.setOnClickListener(v -> saveStudentProfile());

        // Get the currently logged-in student.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            showError("Please log in again to view your profile.");
            return;
        }

        // Display authentication information immediately.
        txtStudentEmail.setText(user.getEmail());
        txtStudentRole.setText("Student");

        // Create Firebase references for this student's information.
        userReference = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(user.getUid());

        enrollmentReference = FirebaseDatabase.getInstance()
                .getReference("enrollments")
                .child(user.getUid());

        // Load profile and enrollment information.
        loadStudentData();
    }

    // US-25: Load both profile and enrollment information.
    private void loadStudentData() {

        // Reset loading flags before starting a new request.
        profileLoaded = false;
        enrollmentsLoaded = false;
        loadingFailed = false;

        // Display the loading state while Firebase retrieves the information.
        showLoading();

        // Check that the Firebase references are available.
        if (userReference == null || enrollmentReference == null) {
            showError("Unable to access your profile. Please log in again.");
            return;
        }

        // Load the student's profile information.
        loadStudentProfile();

        // Load the number of purchased courses.
        loadCoursesOwned();
    }

    // Load student name and phone number from Firebase.
    private void loadStudentProfile() {

        userReference.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        // Ignore callbacks if the Fragment view no longer exists.
                        if (!isAdded() || getView() == null) return;

                        currentName = snapshot.child("name")
                                .getValue(String.class);

                        currentPhone = snapshot.child("phone")
                                .getValue(String.class);

                        // Populate the editable profile fields.
                        edtStudentName.setText(
                                currentName != null ? currentName : ""
                        );

                        edtStudentPhone.setText(
                                currentPhone != null ? currentPhone : ""
                        );

                        // Mark the profile request as completed.
                        profileLoaded = true;
                        checkLoadingComplete();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {

                        // Ignore callbacks if the Fragment view no longer exists.
                        if (!isAdded() || getView() == null) return;

                        // Display an error if Firebase rejects the request.
                        loadingFailed = true;
                        showError("Unable to load profile. Please try again.");
                    }
                }
        );
    }

    // Count courses purchased by the student.
    private void loadCoursesOwned() {

        enrollmentReference.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        // Ignore callbacks if the Fragment view no longer exists.
                        if (!isAdded() || getView() == null) return;

                        int courseCount = 0;

                        // Each child represents one enrolled course.
                        for (DataSnapshot courseSnapshot : snapshot.getChildren()) {

                            Object enrollmentData = courseSnapshot.getValue();

                            // Support both Boolean and Map enrollment formats.
                            if (Boolean.TRUE.equals(enrollmentData)
                                    || enrollmentData instanceof Map) {
                                courseCount++;
                            }
                        }

                        // Display the total number of purchased courses.
                        txtCoursesOwned.setText(
                                "Courses owned: " + courseCount
                        );

                        // Mark the enrollment request as completed.
                        enrollmentsLoaded = true;
                        checkLoadingComplete();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {

                        // Ignore callbacks if the Fragment view no longer exists.
                        if (!isAdded() || getView() == null) return;

                        // Display an error if Firebase rejects the request.
                        loadingFailed = true;
                        showError("Unable to load purchased courses. Please try again.");
                    }
                }
        );
    }

    // US-25: Display the profile only after both Firebase requests succeed.
    private void checkLoadingComplete() {

        if (loadingFailed) return;

        if (profileLoaded && enrollmentsLoaded) {
            progressStudentProfile.setVisibility(View.GONE);
            layoutStudentProfileError.setVisibility(View.GONE);
            scrollStudentProfile.setVisibility(View.VISIBLE);
        }
    }

    // US-25: Show the loading indicator and hide the other screen states.
    private void showLoading() {
        progressStudentProfile.setVisibility(View.VISIBLE);
        scrollStudentProfile.setVisibility(View.GONE);
        layoutStudentProfileError.setVisibility(View.GONE);
    }

    // US-25: Show a readable error message and the Retry button.
    private void showError(String message) {

        if (!isAdded() || getView() == null) return;

        progressStudentProfile.setVisibility(View.GONE);
        scrollStudentProfile.setVisibility(View.GONE);

        txtStudentProfileError.setText(message);
        layoutStudentProfileError.setVisibility(View.VISIBLE);
    }

    // Save updated name and phone number.
    private void saveStudentProfile() {

        // Prevent another save while the current request is running.
        if (isSaving) return;

        String name = edtStudentName.getText()
                .toString().trim();

        String phone = edtStudentPhone.getText()
                .toString().trim();

        // Validate the name field.
        if (TextUtils.isEmpty(name)) {
            edtStudentName.setError("Name is required");
            edtStudentName.requestFocus();
            return;
        }

        // Validate the phone field.
        if (TextUtils.isEmpty(phone)) {
            edtStudentPhone.setError("Phone number is required");
            edtStudentPhone.requestFocus();
            return;
        }

        // Make sure the Firebase reference is available.
        if (userReference == null) {
            Toast.makeText(
                    requireContext(),
                    "Unable to save profile. Please log in again.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        // Disable the button while the update is running.
        isSaving = true;
        btnSaveStudentProfile.setEnabled(false);
        btnSaveStudentProfile.setText("Saving...");

        // Update only the student's name and phone number.
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);

        userReference.updateChildren(updates)
                .addOnCompleteListener(task -> {

                    // Ignore UI updates if the Fragment view has been destroyed.
                    if (!isAdded() || getView() == null) return;

                    // Re-enable the save button after the request finishes.
                    isSaving = false;
                    btnSaveStudentProfile.setEnabled(true);
                    btnSaveStudentProfile.setText("Save Changes");

                    if (task.isSuccessful()) {

                        currentName = name;
                        currentPhone = phone;

                        Toast.makeText(
                                requireContext(),
                                "Profile updated successfully!",
                                Toast.LENGTH_SHORT
                        ).show();

                    } else {

                        // Display the Firebase error if the update fails.
                        String errorMessage = task.getException() != null
                                ? task.getException().getMessage()
                                : "Unknown error";

                        Toast.makeText(
                                requireContext(),
                                "Failed to update profile: " + errorMessage,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {

        // Release references to views when the Fragment view is destroyed.
        scrollStudentProfile = null;
        progressStudentProfile = null;
        layoutStudentProfileError = null;
        txtStudentProfileError = null;
        btnRetryStudentProfile = null;

        edtStudentName = null;
        edtStudentPhone = null;
        txtStudentEmail = null;
        txtStudentRole = null;
        txtCoursesOwned = null;

        btnSaveStudentProfile = null;
        btnStudentProfileLogout = null;

        super.onDestroyView();
    }
}
