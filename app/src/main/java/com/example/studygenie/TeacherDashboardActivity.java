package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * US-04: Teacher lands here after login.
 * US-05: Log out from the top bar.
 * US-06: Bottom navigation (My Courses, Sales, Profile) + "Add course" button.
 */
public class TeacherDashboardActivity extends AppCompatActivity {

    private static final String KEY_SELECTED_TAB = "selected_tab";

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;
    private ExtendedFloatingActionButton fabAddCourse;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            RoleRouter.logout(this);
            return;
        }

        setContentView(R.layout.activity_teacher_dashboard);

        toolbar = findViewById(R.id.toolbarTeacher);
        setSupportActionBar(toolbar);

        bottomNav = findViewById(R.id.bottomNavTeacher);
        fabAddCourse = findViewById(R.id.fabAddCourse);

        // "Add course" opens Smit's US-07 screen
        fabAddCourse.setOnClickListener(v ->
                startActivity(new Intent(this, CreateCourseActivity.class)));

        bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId(), true);
            return true;
        });
        // Tapping the tab that's already open does nothing (no reload)
        bottomNav.setOnItemReselectedListener(item -> { });

        if (savedInstanceState == null) {
            // First launch: open My Courses
            showTab(R.id.nav_my_courses, true);
        } else {
            // After rotation the fragment is restored automatically;
            // just fix the title and the button for the tab that was open.
            int savedTab = savedInstanceState.getInt(KEY_SELECTED_TAB, R.id.nav_my_courses);
            showTab(savedTab, false);
        }
    }

    private void showTab(@IdRes int itemId, boolean loadFragment) {
        Fragment fragment;
        String title;

        if (itemId == R.id.nav_sales) {
            fragment = new SalesFragment();
            title = "Sales";
        } else if (itemId == R.id.nav_profile) {
            fragment = new TeacherProfileFragment();
            title = "Profile";
        } else {
            fragment = new MyCoursesFragment();
            title = "My Courses";
        }

        if (loadFragment) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.teacherFragmentContainer, fragment)
                    .commit();
        }

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }

        // The "Add course" button only makes sense on the My Courses tab
        fabAddCourse.setVisibility(itemId == R.id.nav_my_courses ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (bottomNav != null) {
            outState.putInt(KEY_SELECTED_TAB, bottomNav.getSelectedItemId());
        }
    }

    // US-05: "Log out" in the top bar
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