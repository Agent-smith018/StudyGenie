package com.example.studygenie;

import android.graphics.Color;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class CreateCourseActivity extends AppCompatActivity {

    EditText edtCourseName, edtCourseDescription,editCoursePrice, edtCourseContentUrl,edtCourseCategory;
    Spinner spinnerLevel;
    Button btnCreateCourse;

    DatabaseReference database;
    FirebaseUser user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_create_course);

        edtCourseName = findViewById(R.id.edtCourseName);
        edtCourseDescription = findViewById(R.id.edtCourseDescription);
        editCoursePrice = findViewById(R.id.edtCoursePrice);
        edtCourseContentUrl = findViewById(R.id.edtCourseContentUrl);
        edtCourseCategory = findViewById(R.id.edtCourseCategory);

        spinnerLevel = findViewById(R.id.spinnerLevel);

        btnCreateCourse = findViewById(R.id.btnCreateCourse);

        database = FirebaseDatabase.getInstance().getReference();
        user = FirebaseAuth.getInstance().getCurrentUser();

        if(user == null){
            RoleRouter.logout(this);
            return;
        }


        String[] levels = {"Select Level", "Beginner", "Intermediate", "Advanced"};

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, levels);
        spinnerLevel.setAdapter(adapter);


        btnCreateCourse.setOnClickListener(v -> createCourse());
    }


    private void createCourse() {

        String courseName = edtCourseName.getText().toString().trim();
        String courseDescription = edtCourseDescription.getText().toString().trim();
        String courseCategory = edtCourseCategory.getText().toString().trim();
        String cousreLevel = spinnerLevel.getSelectedItem().toString().trim();
        String coursePrice = editCoursePrice.getText().toString().trim();
        String courseContentUrl = edtCourseContentUrl.getText().toString().trim();


        // validation course name
        if(courseName.isEmpty()){
            edtCourseName.setError("Course name is required");
            edtCourseName.requestFocus();
            return;
        }

        // validation course description
        if(courseDescription.isEmpty()){
            edtCourseDescription.setError("Course description is required");
            edtCourseDescription.requestFocus();
            return;
        }

        // validation course category
        if(courseCategory.isEmpty()){
            edtCourseCategory.setError("Course category is required");
            edtCourseCategory.requestFocus();
            return;
        }

        // validation course level
        if(cousreLevel.equals("Select Level")){
            setSpinnerError(spinnerLevel,"Course level is required");
            return;
        }

        // validation course price
        if(coursePrice.isEmpty()){
            editCoursePrice.setError("Course price is required");
            editCoursePrice.requestFocus();
            return;
        }




        double price;

        try {
            price = Double.parseDouble(coursePrice.trim().replace(',', '.'));

            if (!Double.isFinite(price) || price < 0) {
                editCoursePrice.setError("Enter a valid price");
                editCoursePrice.requestFocus();
                return;
            }

        } catch (NumberFormatException e) {
            editCoursePrice.setError("Invalid price format");
            editCoursePrice.requestFocus();
            return;
        }



        // validation course content url
        if(courseContentUrl.isEmpty()
                || !Patterns.WEB_URL.matcher(courseContentUrl).matches()
                || !(courseContentUrl.startsWith("https://")
                || courseContentUrl.startsWith("http://"))){
            edtCourseContentUrl.setError("Course content url is required");
            edtCourseContentUrl.requestFocus();
            return;
        }


        saveCourse(courseName,courseDescription,courseCategory,cousreLevel,price,courseContentUrl);




    }
    private void setSpinnerError(Spinner spinner, String errorMessage) {
        View selectedView = spinner.getSelectedView();
        if (selectedView != null && selectedView instanceof TextView) {
            spinner.requestFocus();
            TextView selectedTextView = (TextView) selectedView;
            selectedTextView.setError(errorMessage); // Displays the red error icon
            selectedTextView.setTextColor(Color.RED); // Optional: highlights the text in red
            selectedTextView.setText(errorMessage);   // Optional: replaces placeholder text with the error
        }
    }


    private void saveCourse(
            String title,String description,
            String category,String level,
            double price,String contentUrl) {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if(user == null){
            RoleRouter.logout(this);
            return;
        }

        btnCreateCourse.setEnabled(false);

        //Read teacher information from database
        DatabaseReference teacherRef = database.child("users").child(user.getUid());

        teacherRef.addListenerForSingleValueEvent(new ValueEventListener() {

            @Override
            public void onDataChange(DataSnapshot snapshot) {

                String role = snapshot.child("role").getValue(String.class);
                String teacherName = snapshot.child("name").getValue(String.class);

                if (!"teacher".equalsIgnoreCase(role)) {
                    btnCreateCourse.setEnabled(true);

                    Toast.makeText(CreateCourseActivity.this, "" +
                            "Only teachers can create courses", Toast.LENGTH_SHORT).show();
                    return;
                }

                //Create unique courser ID
                DatabaseReference courseRef = database.child("courses").push();

                String courseId = courseRef.getKey();


                if (courseId == null) {
                    btnCreateCourse.setEnabled(true);
                    Toast.makeText(CreateCourseActivity.this, "Failed to create course", Toast.LENGTH_SHORT).show();
                    return;

                }

                //Prepare course information

                Map<String, Object> courseInfo = new HashMap<>();

                courseInfo.put("teacherId", user.getUid());
                courseInfo.put("teacherName", teacherName != null ? teacherName : "");
                courseInfo.put("title", title);
                courseInfo.put("description", description);
                courseInfo.put("category", category);
                courseInfo.put("level", level);
                courseInfo.put("priceCad", price);
                courseInfo.put("contentUrl", contentUrl);
                courseInfo.put("createdAt", ServerValue.TIMESTAMP);

                //Save course information to database

                courseRef.setValue(courseInfo)
                        .addOnCompleteListener(task -> {

                            btnCreateCourse.setEnabled(true);

                            if (task.isSuccessful()) {
                                Toast.makeText(CreateCourseActivity.this, "Course created successfully", Toast.LENGTH_SHORT).show();
                                finish();
                            } else {
                                String message = task.getException() != null ?
                                        task.getException().getMessage() : "Unknown error";

                                Toast.makeText(CreateCourseActivity.this, "Failed to create course: " + message, Toast.LENGTH_SHORT).show();
                            }
                        });
            }

            @Override
            public void onCancelled(com.google.firebase.database.DatabaseError error) {
                btnCreateCourse.setEnabled(true);
                Toast.makeText(CreateCourseActivity.this, "Failed to create course: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });





    }
}