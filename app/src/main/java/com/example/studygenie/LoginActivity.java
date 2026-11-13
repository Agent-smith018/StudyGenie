package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

public class LoginActivity extends AppCompatActivity {

    public static final String EXTRA_EMAIL = "extra_email";

    private EditText edtEmail, edtPassword;
    private Button btnLogin;
    private ProgressBar progressLogin;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        edtEmail = findViewById(R.id.edtLoginEmail);
        edtPassword = findViewById(R.id.edtLoginPassword);
        CheckBox checkShowPassword = findViewById(R.id.checkLoginShowPassword);
        btnLogin = findViewById(R.id.btnLogin);
        TextView txtForgotPassword = findViewById(R.id.txtForgotPassword);
        TextView txtRegister = findViewById(R.id.txtRegister);
        progressLogin = findViewById(R.id.progressLogin);

        auth = FirebaseAuth.getInstance();

        // Pre-fill email when coming from Register
        String email = getIntent().getStringExtra(EXTRA_EMAIL);
        if (email != null) {
            edtEmail.setText(email);
            edtPassword.requestFocus();
        }

        checkShowPassword.setOnCheckedChangeListener((b, isChecked) -> {
            edtPassword.setInputType(isChecked
                    ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            edtPassword.setSelection(edtPassword.length());
        });

        btnLogin.setOnClickListener(v -> loginUser());
        txtForgotPassword.setOnClickListener(v -> showResetPasswordDialog());
        txtRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
    }

    private void loginUser() {
        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString();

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
        if (password.isEmpty()) {
            edtPassword.setError("Password is required");
            edtPassword.requestFocus();
            return;
        }

        setLoading(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        RoleRouter.routeToDashboard(this, message -> {
                            setLoading(false);
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                        });
                    } else {
                        setLoading(false);
                        Exception e = task.getException();
                        String msg;
                        if (e instanceof FirebaseAuthInvalidUserException) {
                            msg = "No account found with this email.";
                        } else if (e instanceof FirebaseAuthInvalidCredentialsException) {
                            msg = "Incorrect email or password.";
                        } else {
                            msg = "Login failed. Please try again.";
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                    }
                });
    }

    // US-05: Forgot password
    private void showResetPasswordDialog() {
        EditText input = new EditText(this);
        input.setHint("Email address");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setText(edtEmail.getText().toString().trim());

        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Reset password")
                .setMessage("We'll send a password reset link to your email.")
                .setView(box)
                .setPositiveButton("Send", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String email = input.getText().toString().trim();
                    if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        input.setError("Please enter a valid email");
                        return;
                    }
                    auth.sendPasswordResetEmail(email).addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Reset link sent. Check your inbox and spam.",
                                    Toast.LENGTH_LONG).show();
                            dialog.dismiss();
                        } else {
                            input.setError("Could not send reset email");
                        }
                    });
                }));
        dialog.show();
    }

    private void setLoading(boolean loading) {
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnLogin.setText(loading ? "Logging in..." : "Login");
    }
}