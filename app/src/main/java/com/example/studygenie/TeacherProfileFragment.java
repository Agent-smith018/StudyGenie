package com.example.studygenie;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

/**
 * US-06: "Profile" tab. Shows the teacher's name, role and email
 * from users/<uid>, plus a Log out button.
 */
public class TeacherProfileFragment extends Fragment {

    public TeacherProfileFragment() {
        super(R.layout.fragment_teacher_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView txtName = view.findViewById(R.id.txtProfileName);
        TextView txtRole = view.findViewById(R.id.txtProfileRole);
        TextView txtEmail = view.findViewById(R.id.txtProfileEmail);
        Button btnLogout = view.findViewById(R.id.btnProfileLogout);

        btnLogout.setOnClickListener(v -> RoleRouter.confirmLogout(requireActivity()));

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        // Show the email right away, then fill in name + role from the database
        txtEmail.setText(user.getEmail());
        txtName.setText("Loading...");

        FirebaseDatabase.getInstance().getReference("users")
                .child(user.getUid())
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        // The user may have switched tabs before Firebase answered
                        if (!isAdded()) {
                            return;
                        }
                        String name = snapshot.child("name").getValue(String.class);
                        String role = snapshot.child("role").getValue(String.class);

                        txtName.setText(name != null && !name.isEmpty() ? name : "No name");
                        txtRole.setText("teacher".equalsIgnoreCase(role) ? "Teacher" : role);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (isAdded()) {
                            txtName.setText("Could not load profile");
                        }
                    }
                });
    }
}