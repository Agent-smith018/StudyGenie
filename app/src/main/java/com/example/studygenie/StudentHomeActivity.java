package com.example.studygenie;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.stripe.android.PaymentConfiguration;

/**
 * US-04: Student lands here after login.
 * US-05: Log out from the top bar.
 * US-11 (Smit) adds BottomNavigationView + fragments.
 */
public class StudentHomeActivity extends AppCompatActivity {

    private static final String KEY_SELECTED_TAB = "selected_tab";

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            RoleRouter.logout(this);
            return;
        }

        setContentView(R.layout.activity_student_home);
        //Stripe initialization

        PaymentConfiguration.init(
                getApplicationContext(),
                StripeConfig.PUBLISHABLE_KEY
        );

        MaterialToolbar toolbar = findViewById(R.id.toolbarStudent);
        setSupportActionBar(toolbar);

        bottomNav = findViewById(R.id.bottomNavStudent);

        bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId(), true);
            return true;
        });

        bottomNav.setOnItemReselectedListener(item -> { });

        if (savedInstanceState == null) {
            showTab(R.id.nav_browse, true);
        } else {
            int savedTab = savedInstanceState.getInt(KEY_SELECTED_TAB, R.id.nav_browse);
            showTab(savedTab, false);
            bottomNav.setSelectedItemId(savedTab);
        }


    }

    private void showTab(@IdRes int itemId, boolean loadFragment) {
        Fragment fragment;
        String title;

        if (itemId == R.id.nav_cart) {
            fragment = new CartFragment();
            title = "Cart";
        } else if (itemId == R.id.nav_orders) {
            fragment = new OrdersFragment();
            title = "Orders";
        } else if (itemId == R.id.nav_student_profile) {
            fragment = new StudentProfileFragment();
            title = "Profile";
        } else {
            fragment = new BrowseFragment();
            title = "Browse";
        }

        if (loadFragment) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.studentFragmentContainer, fragment)
                    .commit();
        }

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (bottomNav != null) {
            outState.putInt(KEY_SELECTED_TAB, bottomNav.getSelectedItemId());
        }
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