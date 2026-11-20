package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * US-04: Teacher lands here after login.
 * US-05: Log out from the top bar.
 * US-06 adds BottomNavigationView + fragments.
 */
public class TeacherDashboardActivity extends AppCompatActivity {

    Button btnCreateCourse;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            RoleRouter.logout(this);
            return;
        }

        setContentView(R.layout.activity_teacher_dashboard);

        MaterialToolbar toolbar = findViewById(R.id.toolbarTeacher);
        setSupportActionBar(toolbar);

        TextView txtWelcome = findViewById(R.id.txtTeacherWelcome);
        txtWelcome.setText("Logged in as " + user.getEmail());

        btnCreateCourse = findViewById(R.id.btnCreateCourse);

        btnCreateCourse.setOnClickListener(v -> {
            startActivity(new Intent(this, CreateCourseActivity.class));
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_logout, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            RoleRouter.confirmLogout(this);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}