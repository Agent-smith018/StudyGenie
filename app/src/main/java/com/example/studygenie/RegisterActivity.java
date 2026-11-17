package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;

public class RegisterActivity extends AppCompatActivity {

    EditText edtName, edtEmail, edtPassword, edtConfirmPassword;
    RadioButton radioStudent, radioTeacher;
    Button btnRegister;
    TextView txtLogin;

    CheckBox checkShowPassword;

    FirebaseAuth auth;
    DatabaseReference usersRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);

        edtName = findViewById(R.id.edtName);
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        edtConfirmPassword = findViewById(R.id.edtConfirmPassword);

        radioStudent = findViewById(R.id.radioStudent);
        radioTeacher = findViewById(R.id.radioTeacher);

        btnRegister = findViewById(R.id.btnRegister);
        txtLogin = findViewById(R.id.txtLogin);

        checkShowPassword = findViewById(R.id.checkShowPassword);
        btnRegister.setOnClickListener(v -> registerUser());

        // US-04: "Already have an account? Login"
        txtLogin.setOnClickListener(v -> openLogin(null));

        auth = FirebaseAuth.getInstance();
        usersRef = FirebaseDatabase.getInstance().getReference("users");

        // To show the password
        checkShowPassword.setOnCheckedChangeListener(
                (buttonView, isChecked) -> {

                    int inputType = isChecked
                            ? InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                            : InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_PASSWORD;

                    edtPassword.setInputType(inputType);
                    edtConfirmPassword.setInputType(inputType);

                    edtPassword.setSelection(edtPassword.length());
                    edtConfirmPassword.setSelection(edtConfirmPassword.length());
                }
        );
    }

    private void registerUser() {
        String name = edtName.getText().toString();
        String email = edtEmail.getText().toString();
        String password = edtPassword.getText().toString();
        String confirmPassword = edtConfirmPassword.getText().toString();

        // validation name
        if (name.isEmpty()) {
            edtName.setError("Name is required");
            edtName.requestFocus();
            return;
        }

        // validation email
        if (email.isEmpty()) {
            edtEmail.setError("Email is required");
            edtEmail.requestFocus();
            return;
        }

        // check email format
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edtEmail.setError("Please provide valid email");
            edtEmail.requestFocus();
            return;
        }

        // validation password
        if (password.isEmpty()) {
            edtPassword.setError("Password is required");
            edtPassword.requestFocus();
            return;
        }

        // check password length
        if (password.length() < 6) {
            edtPassword.setError("Min password length should be 6 characters");
            edtPassword.requestFocus();
            return;
        }

        // validation confirm password
        if (confirmPassword.isEmpty()) {
            edtConfirmPassword.setError("Confirm password is required");
            edtConfirmPassword.requestFocus();
            return;
        }

        // check password match
        if (!password.equals(confirmPassword)) {
            edtConfirmPassword.setError("Password does not match");
            edtConfirmPassword.requestFocus();
            return;
        }

        // Get selected role
        String role = radioStudent.isChecked() ? "student" : "teacher";

        btnRegister.setEnabled(false);
        btnRegister.setText("Registering...");

        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && auth.getCurrentUser() != null) {

                        String uid = auth.getCurrentUser().getUid();

                        // User information
                        HashMap<String, Object> user = new HashMap<>();
                        user.put("name", name);
                        user.put("email", email);
                        user.put("role", role);

                        // Save information in database
                        usersRef.child(uid).setValue(user)
                                .addOnCompleteListener(saveTask -> {
                                    if (saveTask.isSuccessful()) {
                                        // Remember successful registration on this device
                                        getSharedPreferences("login", MODE_PRIVATE)
                                                .edit()
                                                .putBoolean("hasRegistered", true)
                                                .apply();
                                        Toast.makeText(RegisterActivity.this,
                                                "Registration Successful. Please log in.",
                                                Toast.LENGTH_SHORT).show();
                                        // US-04: Firebase signs the new user in automatically,
                                        // so sign out and send them to Login.
                                        auth.signOut();
                                        openLogin(email);
                                    } else {
                                        Toast.makeText(RegisterActivity.this,
                                                "Registration Failed", Toast.LENGTH_SHORT).show();
                                        resetButton();
                                    }
                                });
                    } else {
                        Toast.makeText(RegisterActivity.this, "Registration Failed: "
                                + (task.getException() != null
                                ? task.getException().getMessage()
                                : "Unknown error"), Toast.LENGTH_SHORT).show();
                        resetButton();
                    }
                });
    }

    // US-04: open Login (optionally with the email filled in)
    private void openLogin(String email) {
        Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
        if (email != null) {
            intent.putExtra(LoginActivity.EXTRA_EMAIL, email);
        }
        startActivity(intent);
        finish();
    }

    private void resetButton() {
        btnRegister.setEnabled(true);
        btnRegister.setText("Create Account");
    }
}