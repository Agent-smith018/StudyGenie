






package com.example.studygenie;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * US-14: Student opens a course to see its full details and add it to the cart.
 * Shows "Already purchased" if the student is enrolled (enrollments/<uid>/<courseId>).
 */
public class CourseDetailsActivity extends AppCompatActivity {

    private TextView txtTitle, txtTeacher, txtCategory, txtLevel, txtDescription, txtPrice;
    private TextView txtAlreadyPurchased;
    private Button btnAddToCart;
    private ProgressBar progressDetails;
    private View layoutContent;

    private String courseId;
    private Course course;

    private DatabaseReference courseRef;
    private ValueEventListener courseListener;

    private final NumberFormat priceFormat = NumberFormat.getCurrencyInstance(Locale.CANADA);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_course_details);

        MaterialToolbar toolbar = findViewById(R.id.toolbarDetails);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Course details");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true); // back arrow
        }

        txtTitle = findViewById(R.id.txtDetailsTitle);
        txtTeacher = findViewById(R.id.txtDetailsTeacher);
        txtCategory = findViewById(R.id.txtDetailsCategory);
        txtLevel = findViewById(R.id.txtDetailsLevel);
        txtDescription = findViewById(R.id.txtDetailsDescription);
        txtPrice = findViewById(R.id.txtDetailsPrice);
        txtAlreadyPurchased = findViewById(R.id.txtAlreadyPurchased);
        btnAddToCart = findViewById(R.id.btnAddToCart);
        progressDetails = findViewById(R.id.progressDetails);
        layoutContent = findViewById(R.id.layoutDetailsContent);

        courseId = getIntent().getStringExtra(Course.EXTRA_COURSE_ID);
        if (courseId == null) {
            Toast.makeText(this, "Course not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        btnAddToCart.setOnClickListener(v -> addToCart());

        loadCourse();
        checkIfPurchased();
    }

    // Live, so if the Teacher edits or deletes the course this screen updates
    private void loadCourse() {
        progressDetails.setVisibility(View.VISIBLE);
        layoutContent.setVisibility(View.GONE);

        courseRef = FirebaseDatabase.getInstance().getReference("courses").child(courseId);
        courseListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                progressDetails.setVisibility(View.GONE);

                course = snapshot.getValue(Course.class);
                if (course == null) {
                    Toast.makeText(CourseDetailsActivity.this,
                            "This course is no longer available", Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                course.setCourseId(snapshot.getKey());
                showCourse(course);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progressDetails.setVisibility(View.GONE);
                Toast.makeText(CourseDetailsActivity.this,
                        "Could not load course: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        };
        courseRef.addValueEventListener(courseListener);
    }

    private void showCourse(Course c) {
        layoutContent.setVisibility(View.VISIBLE);

        txtTitle.setText(c.getTitle());
        txtTeacher.setText("by " + valueOr(c.getTeacherName(), "Unknown teacher"));
        txtCategory.setText(valueOr(c.getCategory(), "-"));
        txtLevel.setText(valueOr(c.getLevel(), "-"));
        txtDescription.setText(valueOr(c.getDescription(), "No description"));
        txtPrice.setText(c.getPriceCad() == 0 ? "Free" : priceFormat.format(c.getPriceCad()));
    }

    // "Already purchased" if enrollments/<uid>/<courseId> exists (written by Smit's US-18)
    private void checkIfPurchased() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        FirebaseDatabase.getInstance().getReference("enrollments")
                .child(user.getUid())
                .child(courseId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        setPurchased(snapshot.exists());
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // No enrollments yet / no rule yet: treat as not purchased
                        setPurchased(false);
                    }
                });
    }

    private void setPurchased(boolean purchased) {
        txtAlreadyPurchased.setVisibility(purchased ? View.VISIBLE : View.GONE);
        btnAddToCart.setVisibility(purchased ? View.GONE : View.VISIBLE);
    }

    // US-15 saves the course to carts/<uid>
    private void addToCart() {
        Toast.makeText(this, "Cart comes in US-15", Toast.LENGTH_SHORT).show();
    }

    private static String valueOr(String text, String fallback) {
        return text == null || text.isEmpty() ? fallback : text;
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        if (courseRef != null && courseListener != null) {
            courseRef.removeEventListener(courseListener);
        }
        super.onDestroy();
    }
}