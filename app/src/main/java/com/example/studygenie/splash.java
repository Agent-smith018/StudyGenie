package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class splash extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 2000;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);
        handler.postDelayed(this::goNext, SPLASH_DELAY_MS);
    }

    // US-04: logged in -> dashboard, otherwise -> Login
    private void goNext() {
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            RoleRouter.routeToDashboard(this, message -> {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                openLogin();
            });
        } else {
            openLogin();
        }
    }

    private void openLogin() {
        startActivity(new Intent(splash.this, LoginActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}