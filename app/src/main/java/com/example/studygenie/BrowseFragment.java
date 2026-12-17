package com.example.studygenie;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * US-12: Live list of all courses.
 * US-13: Search by title, teacher, category or description + filter by level.
 *        Filtering happens on the phone, because Realtime Database has no text search;
 *        results update while typing, and live course changes keep the filter.
 * US-25 (Smit): loading, empty and error states.
 */
public class BrowseFragment extends Fragment
        implements StudentCourseAdapter.OnCourseClickListener {

    private RecyclerView recyclerBrowse;
    private LinearLayout layoutEmpty;
    private LinearLayout layoutError;
    private LinearLayout layoutNoResults;
    private ProgressBar progressBrowse;
    private TextView txtBrowseError;
    private TextView txtResultCount;
    private TextView txtNoResults;
    private Button btnRetryBrowse;
    private Button btnClearSearch;
    private EditText edtSearch;
    private ChipGroup chipGroupLevel;

    private StudentCourseAdapter adapter;

    private DatabaseReference coursesRef;
    private ValueEventListener coursesListener;

    // US-13: every course from Firebase, and the current search / filter
    private final List<Course> allCourses = new ArrayList<>();
    private boolean coursesLoaded = false;
    private String searchText = "";
    private String levelFilter = null; // null = all levels

    public BrowseFragment() {
        super(R.layout.fragment_browse);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {

        super.onViewCreated(view, savedInstanceState);

        recyclerBrowse = view.findViewById(R.id.recyclerBrowse);
        layoutEmpty = view.findViewById(R.id.layoutBrowseEmpty);
        layoutError = view.findViewById(R.id.layoutBrowseError);
        layoutNoResults = view.findViewById(R.id.layoutBrowseNoResults);
        progressBrowse = view.findViewById(R.id.progressBrowse);
        txtBrowseError = view.findViewById(R.id.txtBrowseError);
        txtResultCount = view.findViewById(R.id.txtBrowseResultCount);
        txtNoResults = view.findViewById(R.id.txtBrowseNoResults);
        btnRetryBrowse = view.findViewById(R.id.btnRetryBrowse);
        btnClearSearch = view.findViewById(R.id.btnClearSearch);
        edtSearch = view.findViewById(R.id.edtBrowseSearch);
        chipGroupLevel = view.findViewById(R.id.chipGroupLevel);

        adapter = new StudentCourseAdapter(this);

        recyclerBrowse.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );
        recyclerBrowse.setAdapter(adapter);

        coursesRef = FirebaseDatabase.getInstance()
                .getReference("courses");

        btnRetryBrowse.setOnClickListener(v -> loadCourses());
        setUpSearch();

        loadCourses();
    }

    // ---------- US-13: search + level filter ----------

    private void setUpSearch() {
        // Results update while the student types
        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                searchText = s.toString().trim();
                applyFilters();
            }
        });

        // The keyboard's search button just closes the keyboard
        edtSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                return true;
            }
            return false;
        });

        chipGroupLevel.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int id = checkedIds.isEmpty() ? R.id.chipLevelAll : checkedIds.get(0);
            if (id == R.id.chipLevelBeginner) {
                levelFilter = "Beginner";
            } else if (id == R.id.chipLevelIntermediate) {
                levelFilter = "Intermediate";
            } else if (id == R.id.chipLevelAdvanced) {
                levelFilter = "Advanced";
            } else {
                levelFilter = null;
            }
            applyFilters();
        });

        btnClearSearch.setOnClickListener(v -> {
            edtSearch.setText("");
            chipGroupLevel.check(R.id.chipLevelAll);
            hideKeyboard();
        });
    }

    private void applyFilters() {
        if (!isAdded() || getView() == null || adapter == null || !coursesLoaded) {
            return;
        }

        List<Course> results = new ArrayList<>();
        for (Course course : allCourses) {
            if (matchesLevel(course) && matchesSearch(course)) {
                results.add(course);
            }
        }
        showResults(results);
    }

    private boolean matchesLevel(Course course) {
        return levelFilter == null || levelFilter.equalsIgnoreCase(course.getLevel());
    }

    /** Every word typed must appear in the title, teacher, category or description. */
    private boolean matchesSearch(Course course) {
        if (searchText.isEmpty()) {
            return true;
        }

        String haystack = (safe(course.getTitle()) + " " + safe(course.getTeacherName()) + " "
                + safe(course.getCategory()) + " " + safe(course.getDescription()))
                .toLowerCase(Locale.ROOT);

        for (String word : searchText.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!word.isEmpty() && !haystack.contains(word)) {
                return false;
            }
        }
        return true;
    }

    private static String safe(String text) {
        return text == null ? "" : text;
    }

    private boolean isFiltering() {
        return !searchText.isEmpty() || levelFilter != null;
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager)
                requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && edtSearch != null) {
            imm.hideSoftInputFromWindow(edtSearch.getWindowToken(), 0);
        }
        if (edtSearch != null) {
            edtSearch.clearFocus();
        }
    }

    // ---------- Loading courses ----------

    private void loadCourses() {

        if (!isAdded() || getView() == null || coursesRef == null) {
            return;
        }

        // Remove any previous listener before retrying.
        if (coursesListener != null) {
            coursesRef.removeEventListener(coursesListener);
            coursesListener = null;
        }

        showLoading();

        coursesListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!isAdded() || getView() == null) {
                    return;
                }

                List<Course> courses = new ArrayList<>();

                for (DataSnapshot child : snapshot.getChildren()) {

                    Course course = child.getValue(Course.class);

                    if (course != null) {
                        course.setCourseId(child.getKey());
                        courses.add(course);
                    }
                }

                // Newest courses first.
                courses.sort((a, b) -> Long.compare(
                        b.getCreatedAt() != null ? b.getCreatedAt() : 0L,
                        a.getCreatedAt() != null ? a.getCreatedAt() : 0L
                ));

                allCourses.clear();
                allCourses.addAll(courses);
                coursesLoaded = true;

                // Keep the student's search when courses change live
                applyFilters();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                if (!isAdded() || getView() == null) {
                    return;
                }

                showError("Could not load courses. Please try again.");
            }
        };

        // Live updates: new, edited and deleted courses appear automatically.
        coursesRef.addValueEventListener(coursesListener);
    }

    // ---------- Screen states ----------

    private void showLoading() {

        progressBrowse.setVisibility(View.VISIBLE);
        recyclerBrowse.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutNoResults.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);
        txtResultCount.setVisibility(View.GONE);
    }

    private void showResults(List<Course> results) {

        progressBrowse.setVisibility(View.GONE);
        layoutError.setVisibility(View.GONE);

        adapter.setCourses(results);

        boolean noCoursesAtAll = allCourses.isEmpty();
        boolean noMatches = !noCoursesAtAll && results.isEmpty();

        layoutEmpty.setVisibility(noCoursesAtAll ? View.VISIBLE : View.GONE);
        layoutNoResults.setVisibility(noMatches ? View.VISIBLE : View.GONE);
        recyclerBrowse.setVisibility(results.isEmpty() ? View.GONE : View.VISIBLE);

        if (noMatches) {
            txtNoResults.setText(searchText.isEmpty()
                    ? "No " + levelFilter + " courses yet"
                    : "No courses match \"" + searchText + "\"");
        }

        // "8 courses" or, while searching, "3 of 8 courses"
        if (noCoursesAtAll) {
            txtResultCount.setVisibility(View.GONE);
        } else {
            txtResultCount.setVisibility(View.VISIBLE);
            String noun = allCourses.size() == 1 ? " course" : " courses";
            txtResultCount.setText(isFiltering()
                    ? results.size() + " of " + allCourses.size() + noun
                    : allCourses.size() + noun);
        }
    }

    private void showError(String message) {

        progressBrowse.setVisibility(View.GONE);
        recyclerBrowse.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);
        layoutNoResults.setVisibility(View.GONE);
        txtResultCount.setVisibility(View.GONE);

        layoutError.setVisibility(View.VISIBLE);
        txtBrowseError.setText(message);
    }

    // US-14: Open course details.
    @Override
    public void onCourseClick(Course course) {

        if (!isAdded() || course == null || course.getCourseId() == null) {
            return;
        }

        hideKeyboard();

        Intent intent = new Intent(
                requireContext(),
                CourseDetailsActivity.class
        );

        intent.putExtra(
                Course.EXTRA_COURSE_ID,
                course.getCourseId()
        );

        startActivity(intent);
    }

    @Override
    public void onDestroyView() {

        if (coursesRef != null && coursesListener != null) {
            coursesRef.removeEventListener(coursesListener);
        }

        coursesListener = null;
        coursesLoaded = false;
        allCourses.clear();
        searchText = "";
        levelFilter = null;
        recyclerBrowse = null;
        layoutEmpty = null;
        layoutError = null;
        layoutNoResults = null;
        progressBrowse = null;
        txtBrowseError = null;
        txtResultCount = null;
        txtNoResults = null;
        btnRetryBrowse = null;
        btnClearSearch = null;
        edtSearch = null;
        chipGroupLevel = null;
        adapter = null;

        super.onDestroyView();
    }
}