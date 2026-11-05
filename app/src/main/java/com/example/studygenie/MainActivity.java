
package com.example.studygenie;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class MainActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private DatabaseReference database;

    private EditText edtEmail, edtPassword;
    private TextView txtStatus;
    private Button btnTestFirebase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        txtStatus = findViewById(R.id.txtStatus);
        btnTestFirebase = findViewById(R.id.btnTestFirebase);

        auth = FirebaseAuth.getInstance();

        // Use the exact database URL if your region requires it.
        database = FirebaseDatabase.getInstance()
                .getReference("connectionTests");

        btnTestFirebase.setOnClickListener(v -> testFirebase());
    }

    private void testFirebase() {

        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString();

        if (email.isEmpty() || password.isEmpty()) {
            txtStatus.setText("Enter email and password.");
            return;
        }

        btnTestFirebase.setEnabled(false);
        txtStatus.setText("Signing in...");

        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (!task.isSuccessful()
                            || auth.getCurrentUser() == null) {

                        txtStatus.setText(
                                "Authentication failed: "
                                        + (task.getException() != null
                                        ? task.getException().getMessage()
                                        : "Unknown error")
                        );

                        btnTestFirebase.setEnabled(true);
                        return;
                    }

                    txtStatus.setText(
                            "Authentication successful!\nTesting database..."
                    );

                    String uid = auth.getCurrentUser().getUid();

                    DatabaseReference testRef = database.child(uid);

                    testRef.setValue("StudyGenie Connected")
                            .addOnCompleteListener(writeTask -> {

                                if (!writeTask.isSuccessful()) {
                                    txtStatus.setText(
                                            "Database write failed: "
                                                    + writeTask.getException()
                                    );
                                    btnTestFirebase.setEnabled(true);
                                    return;
                                }

                                testRef.get().addOnCompleteListener(readTask -> {

                                    if (readTask.isSuccessful()
                                            && readTask.getResult() != null) {

                                        String value = readTask.getResult()
                                                .getValue(String.class);

                                        if ("StudyGenie Connected".equals(value)) {

                                            txtStatus.setText(
                                                    "Authentication: SUCCESS\n"
                                                            + "Database Write: SUCCESS\n"
                                                            + "Database Read: SUCCESS\n\n"
                                                            + "StudyGenie Firebase connected!"
                                            );

                                            // Remove temporary test data.
                                            testRef.removeValue();

                                        } else {
                                            txtStatus.setText(
                                                    "Database returned unexpected data."
                                            );
                                        }

                                    } else {
                                        txtStatus.setText(
                                                "Database read failed: "
                                                        + readTask.getException()
                                        );
                                    }

                                    btnTestFirebase.setEnabled(true);
                                });
                            });
                });
    }
}
