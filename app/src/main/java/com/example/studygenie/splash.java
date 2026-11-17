package com.example.studygenie;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class splash extends AppCompatActivity {

    private FirebaseAuth auth;

    private static final long SPLASH_DELAY_MS = 2000;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);
        auth = FirebaseAuth.getInstance();
        handler.postDelayed(() -> checkUser(), SPLASH_DELAY_MS);
    }

    //Show respective screen base on user current status
    private void checkUser() {
        FirebaseUser currentUser = auth.getCurrentUser();

        // Already logged in: check student or teacher role
        if (currentUser != null) {
            RoleRouter.routeToDashboard(this, message -> {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                openScreen(LoginActivity.class);
            });
        } else {
            // Not logged in: check local registration history
            SharedPreferences prefs = getSharedPreferences("login", MODE_PRIVATE);

            boolean hasRegistered = prefs.getBoolean("hasRegistered", false);

            if (hasRegistered) {

                //Register previously but not logged in
                openScreen(LoginActivity.class);
            } else {
                //Not register previously
                openScreen(RegisterActivity.class);
            }
        }
    }

    private void openScreen(Class<?> target) {

        Intent intent = new Intent(this, target);

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    // US-04: logged in -> dashboard, otherwise -> Login
//    private void goNext() {
//        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
//            RoleRouter.routeToDashboard(this, message -> {
//                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
//                openLogin();
//            });
//        } else {
//            openLogin();
//        }
//    }
//
//    private void openLogin() {
//        startActivity(new Intent(splash.this, LoginActivity.class));
//        finish();
//    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}