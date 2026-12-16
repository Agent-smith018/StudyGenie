
package com.example.studygenie;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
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

    private DatabaseReference userReference;
    private DatabaseReference enrollmentReference;

    private String currentName = "";
    private String currentPhone = "";

    public StudentProfileFragment() {
        super(R.layout.fragment_student_profile);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        // Connect XML views
        edtStudentName = view.findViewById(R.id.edtStudentName);
        edtStudentPhone = view.findViewById(R.id.edtStudentPhone);

        txtStudentEmail = view.findViewById(R.id.txtStudentEmail);
        txtStudentRole = view.findViewById(R.id.txtStudentRole);
        txtCoursesOwned = view.findViewById(R.id.txtCoursesOwned);

        btnSaveStudentProfile =
                view.findViewById(R.id.btnSaveStudentProfile);

        btnStudentProfileLogout =
                view.findViewById(R.id.btnStudentProfileLogout);

        // Logout
        btnStudentProfileLogout.setOnClickListener(
                v -> RoleRouter.confirmLogout(requireActivity())
        );

        // Get currently logged-in student
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    requireContext(),
                    "Please log in again.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        // Firebase references
        userReference = FirebaseDatabase.getInstance()
                .getReference("users")
                .child(user.getUid());

        enrollmentReference = FirebaseDatabase.getInstance()
                .getReference("enrollments")
                .child(user.getUid());

        // Show email and role
        txtStudentEmail.setText(user.getEmail());
        txtStudentRole.setText("Student");

        // Load profile information
        loadStudentProfile();

        // Load number of purchased courses
        loadCoursesOwned();

        // Save profile changes
        btnSaveStudentProfile.setOnClickListener(v -> saveStudentProfile());
    }

    // Load student information from Firebase
    private void loadStudentProfile() {

        userReference.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        if (!isAdded()) return;

                        currentName = snapshot.child("name")
                                .getValue(String.class);

                        currentPhone = snapshot.child("phone")
                                .getValue(String.class);

                        edtStudentName.setText(
                                currentName != null ? currentName : ""
                        );

                        edtStudentPhone.setText(
                                currentPhone != null ? currentPhone : ""
                        );
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {

                        if (!isAdded()) return;

                        Toast.makeText(
                                requireContext(),
                                "Unable to load profile: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    // Count courses purchased by the student

    private void loadCoursesOwned() {

        enrollmentReference.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        if (!isAdded()) return;

                        int courseCount = 0;

                        // Each child represents one enrolled course.
                        for (DataSnapshot courseSnapshot :
                                snapshot.getChildren()) {

                            Object enrollmentData =
                                    courseSnapshot.getValue();

                            // Support both Boolean and Map enrollment formats.
                            if (Boolean.TRUE.equals(enrollmentData)
                                    || enrollmentData instanceof java.util.Map) {
                                courseCount++;
                            }
                        }

                        txtCoursesOwned.setText(
                                "Courses owned: " + courseCount
                        );
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {

                        if (!isAdded()) return;

                        Toast.makeText(
                                requireContext(),
                                "Unable to load courses: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }


    // Save updated name and phone number
    private void saveStudentProfile() {

        String name = edtStudentName.getText()
                .toString().trim();

        String phone = edtStudentPhone.getText()
                .toString().trim();

        // Validate name
        if (TextUtils.isEmpty(name)) {
            edtStudentName.setError("Name is required");
            edtStudentName.requestFocus();
            return;
        }

        // Validate phone
        if (TextUtils.isEmpty(phone)) {
            edtStudentPhone.setError("Phone number is required");
            edtStudentPhone.requestFocus();
            return;
        }

        // Disable button while saving
        btnSaveStudentProfile.setEnabled(false);
        btnSaveStudentProfile.setText("Saving...");

        // Update only name and phone
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);

        userReference.updateChildren(updates)
                .addOnCompleteListener(task -> {

                    if (!isAdded()) return;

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

                        Toast.makeText(
                                requireContext(),
                                "Failed to update profile: "
                                        + (task.getException() != null
                                        ? task.getException().getMessage()
                                        : "Unknown error"),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }
}
