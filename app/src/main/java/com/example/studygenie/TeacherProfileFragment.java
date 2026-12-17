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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * US-06: "Profile" tab of the Teacher dashboard (email, role, log out).
 * US-22: The teacher can edit their name and phone number.
 *  - Same pattern as Smit's Student profile (loading / error / save states).
 *  - A new name is also copied to all of the teacher's courses (courses/<id>/teacherName),
 *    so students see the new name in Browse and course details.
 *  - Shows quick stats: courses, students and total earned (from teacherSales).
 */
public class TeacherProfileFragment extends Fragment {

    private static final int MAX_NAME_LENGTH = 60;
    private static final String PHONE_PATTERN = "^[+0-9 ()-]{7,20}$";

    private ScrollView scrollProfile;
    private ProgressBar progressProfile;
    private LinearLayout layoutError;
    private TextView txtError;
    private Button btnRetry;

    private TextView txtName, txtRole, txtEmail;
    private TextView txtStatCourses, txtStatStudents, txtStatEarned;
    private EditText edtName, edtPhone;
    private Button btnSave, btnLogout;

    private DatabaseReference userRef;
    private String uid;

    private String savedName = "";
    private String savedPhone = "";
    private final List<String> myCourseIds = new ArrayList<>();
    private boolean isSaving = false;

    public TeacherProfileFragment() {
        super(R.layout.fragment_teacher_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        scrollProfile = view.findViewById(R.id.scrollTeacherProfile);
        progressProfile = view.findViewById(R.id.progressTeacherProfile);
        layoutError = view.findViewById(R.id.layoutTeacherProfileError);
        txtError = view.findViewById(R.id.txtTeacherProfileError);
        btnRetry = view.findViewById(R.id.btnRetryTeacherProfile);

        txtName = view.findViewById(R.id.txtProfileName);
        txtRole = view.findViewById(R.id.txtProfileRole);
        txtEmail = view.findViewById(R.id.txtProfileEmail);
        txtStatCourses = view.findViewById(R.id.txtStatCourses);
        txtStatStudents = view.findViewById(R.id.txtStatStudents);
        txtStatEarned = view.findViewById(R.id.txtStatEarned);
        edtName = view.findViewById(R.id.edtTeacherName);
        edtPhone = view.findViewById(R.id.edtTeacherPhone);
        btnSave = view.findViewById(R.id.btnSaveTeacherProfile);
        btnLogout = view.findViewById(R.id.btnProfileLogout);

        btnLogout.setOnClickListener(v -> RoleRouter.confirmLogout(requireActivity()));
        btnRetry.setOnClickListener(v -> loadProfile());
        btnSave.setOnClickListener(v -> saveProfile());

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            showError("Please log in again to view your profile.");
            return;
        }

        uid = user.getUid();
        txtEmail.setText(user.getEmail());
        userRef = FirebaseDatabase.getInstance().getReference("users").child(uid);

        loadProfile();
    }

    // ---------- Load ----------

    private void loadProfile() {
        if (userRef == null) {
            return;
        }
        showLoading();

        userRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded() || getView() == null) {
                    return;
                }

                String name = snapshot.child("name").getValue(String.class);
                String phone = snapshot.child("phone").getValue(String.class);
                String role = snapshot.child("role").getValue(String.class);

                savedName = name != null ? name : "";
                savedPhone = phone != null ? phone : "";

                txtName.setText(savedName.isEmpty() ? "No name" : savedName);
                txtRole.setText("teacher".equalsIgnoreCase(role) ? "Teacher" : String.valueOf(role));
                edtName.setText(savedName);
                edtPhone.setText(savedPhone);

                showContent();
                loadStats();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (isAdded() && getView() != null) {
                    showError("Unable to load your profile. Please try again.");
                }
            }
        });
    }

    // Courses count from courses/ (teacherId == me), students + earnings from teacherSales/<uid>
    private void loadStats() {
        FirebaseDatabase db = FirebaseDatabase.getInstance();

        db.getReference("courses").orderByChild("teacherId").equalTo(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        myCourseIds.clear();
                        for (DataSnapshot c : snapshot.getChildren()) {
                            myCourseIds.add(c.getKey());
                        }
                        txtStatCourses.setText(String.valueOf(myCourseIds.size()));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (isAdded() && getView() != null) {
                            txtStatCourses.setText("-");
                        }
                    }
                });

        // teacherSales/<uid>/<orderId>/<courseId> {studentUid, priceCad, ...} (written by the backend)
        db.getReference("teacherSales").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        Set<String> students = new HashSet<>();
                        double earned = 0;
                        for (DataSnapshot order : snapshot.getChildren()) {
                            for (DataSnapshot sale : order.getChildren()) {
                                String student = sale.child("studentUid").getValue(String.class);
                                Double price = sale.child("priceCad").getValue(Double.class);
                                if (student != null) {
                                    students.add(student);
                                }
                                if (price != null) {
                                    earned += price;
                                }
                            }
                        }
                        txtStatStudents.setText(String.valueOf(students.size()));
                        txtStatEarned.setText(String.format(Locale.CANADA, "$%.2f", earned));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (isAdded() && getView() != null) {
                            txtStatStudents.setText("-");
                            txtStatEarned.setText("-");
                        }
                    }
                });
    }

    // ---------- Save ----------

    private void saveProfile() {
        if (isSaving || userRef == null) {
            return;
        }

        String name = edtName.getText().toString().trim();
        String phone = edtPhone.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            edtName.setError("Name is required");
            edtName.requestFocus();
            return;
        }
        if (name.length() > MAX_NAME_LENGTH) {
            edtName.setError("Max " + MAX_NAME_LENGTH + " characters");
            edtName.requestFocus();
            return;
        }
        // Phone is optional for teachers, but must look like a phone number if given
        if (!phone.isEmpty() && !phone.matches(PHONE_PATTERN)) {
            edtPhone.setError("Enter a valid phone number");
            edtPhone.requestFocus();
            return;
        }
        if (name.equals(savedName) && phone.equals(savedPhone)) {
            Toast.makeText(requireContext(), "No changes to save", Toast.LENGTH_SHORT).show();
            return;
        }

        setSaving(true);

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("phone", phone);

        boolean nameChanged = !name.equals(savedName);

        userRef.updateChildren(updates).addOnCompleteListener(task -> {
            if (!isAdded() || getView() == null) {
                return;
            }
            if (!task.isSuccessful()) {
                setSaving(false);
                String message = task.getException() != null
                        ? task.getException().getMessage() : "Unknown error";
                Toast.makeText(requireContext(), "Could not save: " + message, Toast.LENGTH_LONG).show();
                return;
            }

            savedName = name;
            savedPhone = phone;
            txtName.setText(name);

            if (nameChanged && !myCourseIds.isEmpty()) {
                updateCourseTeacherName(name);
            } else {
                setSaving(false);
                Toast.makeText(requireContext(), "Profile updated successfully!", Toast.LENGTH_SHORT).show();
            }
        });
    }

    // One update for all of this teacher's courses: courses/<id>/teacherName
    private void updateCourseTeacherName(String name) {
        Map<String, Object> courseUpdates = new HashMap<>();
        for (String courseId : myCourseIds) {
            courseUpdates.put(courseId + "/teacherName", name);
        }

        FirebaseDatabase.getInstance().getReference("courses")
                .updateChildren(courseUpdates)
                .addOnCompleteListener(task -> {
                    if (!isAdded() || getView() == null) {
                        return;
                    }
                    setSaving(false);
                    int n = myCourseIds.size();
                    Toast.makeText(requireContext(),
                            task.isSuccessful()
                                    ? "Profile updated. Your name was also updated on " + n
                                    + (n == 1 ? " course." : " courses.")
                                    : "Profile saved, but your courses still show the old name.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void setSaving(boolean saving) {
        isSaving = saving;
        btnSave.setEnabled(!saving);
        btnSave.setText(saving ? "Saving..." : "Save changes");
    }

    // ---------- Screen states ----------

    private void showLoading() {
        progressProfile.setVisibility(View.VISIBLE);
        scrollProfile.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
    }

    private void showContent() {
        progressProfile.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
        scrollProfile.setVisibility(View.VISIBLE);
    }

    private void showError(String message) {
        progressProfile.setVisibility(View.GONE);
        scrollProfile.setVisibility(View.GONE);
        txtError.setText(message);
        layoutError.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        scrollProfile = null;
        progressProfile = null;
        layoutError = null;
        txtError = null;
        btnRetry = null;
        txtName = null;
        txtRole = null;
        txtEmail = null;
        txtStatCourses = null;
        txtStatStudents = null;
        txtStatEarned = null;
        edtName = null;
        edtPhone = null;
        btnSave = null;
        btnLogout = null;
        super.onDestroyView();
    }
}