package com.example.studygenie;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

/**
 * US-05: Sends a Firebase password reset email.
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private EditText edtEmail;
    private Button btnSendReset;
    private ProgressBar progressReset;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        edtEmail = findViewById(R.id.edtResetEmail);
        btnSendReset = findViewById(R.id.btnSendReset);
        progressReset = findViewById(R.id.progressReset);
        TextView txtBackToLogin = findViewById(R.id.txtBackToLogin);

        // Pre-fill with the email typed on the Login screen
        String email = getIntent().getStringExtra(LoginActivity.EXTRA_EMAIL);
        if (email != null) {
            edtEmail.setText(email);
        }

        btnSendReset.setOnClickListener(v -> sendResetEmail());
        txtBackToLogin.setOnClickListener(v -> finish());
    }

    private void sendResetEmail() {
        String email = edtEmail.getText().toString().trim();

        if (email.isEmpty()) {
            edtEmail.setError("Email is required");
            edtEmail.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edtEmail.setError("Please enter a valid email");
            edtEmail.requestFocus();
            return;
        }

        setLoading(true);

        FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                .addOnCompleteListener(this, task -> {
                    setLoading(false);
                    if (task.isSuccessful()) {
                        Toast.makeText(this,
                                "If an account exists for " + email
                                        + ", a reset link has been sent. Check your inbox and spam.",
                                Toast.LENGTH_LONG).show();
                        finish(); // back to Login
                    } else {
                        Toast.makeText(this,
                                "Could not send reset email. Please try again.",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setLoading(boolean loading) {
        progressReset.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSendReset.setEnabled(!loading);
        btnSendReset.setText(loading ? "Sending..." : "Send reset link");
    }
}