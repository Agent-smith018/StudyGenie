package com.example.studygenie;

import android.content.Intent;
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
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

/**
 * US-14: Student opens a course to see its full details and add it to the cart.
 * Shows "Already purchased" if the student is enrolled (enrollments/<uid>/<courseId>).
 * US-15: "Add to cart" saves the course to carts/<uid>/<courseId>.
 * US-17: Price shown in the chosen currency (Frankfurter API).
 * US-29: "Study with AI" button for purchased courses.
 */
public class CourseDetailsActivity extends AppCompatActivity {

    private TextView txtTitle, txtTeacher, txtCategory, txtLevel, txtDescription, txtPrice;
    private TextView txtAlreadyPurchased, txtCurrency;
    private Button btnAddToCart;
    private Button btnStudyWithAi; // US-29
    private ProgressBar progressDetails;
    private View layoutContent;

    private String courseId;
    private Course course;

    private DatabaseReference courseRef;
    private ValueEventListener courseListener;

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
        txtCurrency = findViewById(R.id.txtDetailsCurrency);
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

        // US-29: open the AI study screen for a purchased course
        btnStudyWithAi = findViewById(R.id.btnStudyWithAi);
        btnStudyWithAi.setOnClickListener(v -> {
            Intent intent = new Intent(this, StudyTopicsActivity.class);
            intent.putExtra(Course.EXTRA_COURSE_ID, courseId);
            startActivity(intent);
        });

        // US-17: currency picker, and load today's rates in the background
        txtCurrency.setOnClickListener(v -> CurrencyHelper.showPicker(this, this::showPrice));
        CurrencyHelper.loadRates(success -> showPrice());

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
        showPrice();
    }

    // US-17: price in the chosen currency (falls back to CAD if offline)
    private void showPrice() {
        txtCurrency.setText(CurrencyHelper.getSelected(this) + " \u25BE");
        if (course == null) {
            return;
        }
        txtPrice.setText(course.getPriceCad() == 0
                ? "Free"
                : CurrencyHelper.format(this, course.getPriceCad()));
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
        btnStudyWithAi.setVisibility(purchased ? View.VISIBLE : View.GONE); // US-29
        btnAddToCart.setVisibility(purchased ? View.GONE : View.VISIBLE);
    }

    // US-15: save to carts/<uid>/<courseId> (courseId as key = no duplicates)
    private void addToCart() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || course == null) {
            return;
        }

        DatabaseReference itemRef = FirebaseDatabase.getInstance()
                .getReference("carts")
                .child(user.getUid())
                .child(courseId);

        btnAddToCart.setEnabled(false);

        itemRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    btnAddToCart.setEnabled(true);
                    Toast.makeText(CourseDetailsActivity.this,
                            "Already in your cart", Toast.LENGTH_SHORT).show();
                    return;
                }

                Map<String, Object> item = new HashMap<>();
                item.put("title", course.getTitle());
                item.put("teacherName", course.getTeacherName() != null ? course.getTeacherName() : "");
                item.put("priceCad", course.getPriceCad());
                item.put("addedAt", ServerValue.TIMESTAMP);

                itemRef.setValue(item).addOnCompleteListener(task -> {
                    btnAddToCart.setEnabled(true);
                    Toast.makeText(CourseDetailsActivity.this,
                            task.isSuccessful() ? "Added to cart" : "Could not add to cart",
                            Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                btnAddToCart.setEnabled(true);
                Toast.makeText(CourseDetailsActivity.this,
                        "Could not add to cart: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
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