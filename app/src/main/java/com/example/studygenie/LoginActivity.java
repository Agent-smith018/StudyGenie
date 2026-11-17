package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

/**
 * US-04: Email/password login, then routes the user by role.
 * US-05: "Forgot password?" opens ForgotPasswordActivity.
 */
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

        // US-05: open the Forgot Password screen
        txtForgotPassword.setOnClickListener(v -> {
            Intent intent = new Intent(this, ForgotPasswordActivity.class);
            intent.putExtra(EXTRA_EMAIL, edtEmail.getText().toString().trim());
            startActivity(intent);
        });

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
                        // Remember that this device has used an account
                        getSharedPreferences("login", MODE_PRIVATE)
                                .edit()
                                .putBoolean("hasRegistered", true)
                                .apply();

                        // US-04: route to dashboard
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

    private void setLoading(boolean loading) {
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnLogin.setText(loading ? "Logging in..." : "Login");
    }
}