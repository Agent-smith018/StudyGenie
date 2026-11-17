package com.example.studygenie;

import android.app.Activity;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

/**
 * US-04: reads users/<uid>/role and opens the matching dashboard.
 * US-05: logout with confirmation.
 */
public final class RoleRouter {

    public interface OnRouteFailed {
        void onFailed(String message);
    }

    private RoleRouter() {
    }

    public static void routeToDashboard(@NonNull Activity activity,
                                        @NonNull OnRouteFailed onFailed) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            onFailed.onFailed("You are not logged in.");
            return;
        }

        FirebaseDatabase.getInstance().getReference("users")
                .child(user.getUid()).child("role")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String role = snapshot.getValue(String.class);
                        Class<?> target;
                        if ("teacher".equalsIgnoreCase(role)) {
                            target = TeacherDashboardActivity.class;
                        } else if ("student".equalsIgnoreCase(role)) {
                            target = StudentHomeActivity.class;
                        } else {
                            FirebaseAuth.getInstance().signOut();
                            onFailed.onFailed("Account profile not found. Please register again.");
                            return;
                        }
                        Intent intent = new Intent(activity, target);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        activity.startActivity(intent);
                        activity.finish();
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        onFailed.onFailed("Could not load your account: " + error.getMessage());
                    }
                });
    }

    // US-05: ask first, then log out
    public static void confirmLogout(@NonNull Activity activity) {
        new AlertDialog.Builder(activity)
                .setTitle("Log out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log out", (d, w) -> logout(activity))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // US-05: sign out and return to Login with an empty back stack
    public static void logout(@NonNull Activity activity) {
        FirebaseAuth.getInstance().signOut();
        Intent intent = new Intent(activity, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}