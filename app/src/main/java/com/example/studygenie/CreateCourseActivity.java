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

    private String courseId;
    private boolean isEditing = false;
    private Long originalCreatedAt;

    private String originalTeacherName;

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
        btnCreateCourse.setOnClickListener(v -> createCourse());

        database = FirebaseDatabase.getInstance().getReference();
        user = FirebaseAuth.getInstance().getCurrentUser();

        if(user == null){
            RoleRouter.logout(this);
            return;
        }


        String[] levels = {"Select Level", "Beginner", "Intermediate", "Advanced"};

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, levels);
        spinnerLevel.setAdapter(adapter);


        // Edit course
        // create course change into Update Course
        courseId = getIntent().getStringExtra(Course.EXTRA_COURSE_ID);
        if (courseId != null && !courseId.isEmpty()) {
            isEditing = true;
            btnCreateCourse.setText("Update Course");
            btnCreateCourse.setEnabled(false);
            loadCourse();
        }



    }


    // Load the course from the database and populate the form
    private void loadCourse() {
        DatabaseReference courseRef = database.child("courses").child(courseId);
        courseRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if(!snapshot.exists()) {
                    Toast.makeText(CreateCourseActivity.this, "Course not found", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                String teacherId = snapshot.child("teacherId").getValue(String.class);
                originalTeacherName = snapshot.child("teacherName").getValue(String.class);

                if(user == null || !user.getUid().equals(teacherId)) {
                    Toast.makeText(CreateCourseActivity.this, "You are not authorized to edit this course", Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                edtCourseName.setText(snapshot.child("title").getValue(String.class));
                edtCourseDescription.setText(snapshot.child("description").getValue(String.class));
                edtCourseCategory.setText(snapshot.child("category").getValue(String.class));
                edtCourseContentUrl.setText(snapshot.child("contentUrl").getValue(String.class));

                Double price = snapshot.child("priceCad").getValue(Double.class);

                if(price != null) {
                    editCoursePrice.setText(String.valueOf(price));
                }

                String level = snapshot.child("level").getValue(String.class);
                if (level != null) {
                    int spinnerPosition = ((ArrayAdapter<String>) spinnerLevel.getAdapter()).getPosition(level);
                    if (spinnerPosition >= 0) {
                        spinnerLevel.setSelection(spinnerPosition);
                    }

                }

                originalCreatedAt = snapshot.child("createdAt").getValue(Long.class);
                btnCreateCourse.setEnabled(true);

            }

            @Override
            public void onCancelled(com.google.firebase.database.DatabaseError error) {

                Toast.makeText(CreateCourseActivity.this, "Failed to load course: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                finish();
            }

        });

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
                DatabaseReference courseRef ;
                if(isEditing) {
                    //Update the existing course
                    courseRef = database.child("courses").child(courseId);

                    if (originalCreatedAt == null) {
                        btnCreateCourse.setEnabled(true);
                        Toast.makeText(CreateCourseActivity.this, "Original course date is missing. Cannot update.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }else {
                    //Create a new course
                    courseRef = database.child("courses").push();
                    if (courseRef.getKey() == null) {
                        btnCreateCourse.setEnabled(true);
                        Toast.makeText(CreateCourseActivity.this, "Failed to create course", Toast.LENGTH_SHORT).show();
                        return;
                    }
                }





                //Prepare course information

                Map<String, Object> courseInfo = new HashMap<>();

                courseInfo.put("teacherId", user.getUid());
                if(isEditing){
                    //Preserve the original teacher name
                    courseInfo.put("teacherName",originalTeacherName != null ? originalTeacherName : "");
                }else {
                    courseInfo.put("teacherName", teacherName != null ? teacherName : "");
                }

                courseInfo.put("title", title);
                courseInfo.put("description", description);
                courseInfo.put("category", category);
                courseInfo.put("level", level);
                courseInfo.put("priceCad", price);
                courseInfo.put("contentUrl", contentUrl);

                if(isEditing){
                    // Keep the original creation date
                    courseInfo.put("createdAt", originalCreatedAt);
                }else {
                    // Set the current timestamp as the creation date
                    courseInfo.put("createdAt", ServerValue.TIMESTAMP);
                }


                //Save course information to database

                courseRef.setValue(courseInfo)
                        .addOnCompleteListener(task -> {

                            btnCreateCourse.setEnabled(true);

                            if (task.isSuccessful()) {
                                if (isEditing) {
                                    Toast.makeText(CreateCourseActivity.this, "Course updated successfully", Toast.LENGTH_SHORT).show();

                                }else{
                                    Toast.makeText(CreateCourseActivity.this, "Course created successfully", Toast.LENGTH_SHORT).show();

                                }
                                finish();
                            } else {
                                String message = task.getException() != null ?
                                        task.getException().getMessage() : "Unknown error";

                                Toast.makeText(CreateCourseActivity.this, "Failed to save course: " + message, Toast.LENGTH_SHORT).show();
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