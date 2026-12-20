package com.um.greenverse.module0_auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.um.greenverse.R;
import com.um.greenverse.core.SessionManager;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ProfileFragment extends Fragment {

    private static final String DEFAULT_NAME = "UM Student";
    private static final String DEFAULT_COLLEGE = "UM Campus";

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText nameInput, emailInput, collegeInput, passwordInput;
    private EditText editNameInput, editCollegeInput;

    private LinearLayout authForm, accountPanel, editProfileForm;
    private ProgressBar progress;

    private TextView nameText, emailText, collegeText;
    private TextView pointsText, avatarText;

    private Button loginButton, registerButton, resetPasswordButton;
    private Button logoutButton, editProfileButton;
    private Button saveProfileButton, cancelEditButton;

    private String currentName = "";
    private String currentCollege = "";

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle state) {

        View view = inflater.inflate(
                R.layout.fragment_profile,
                container,
                false
        );

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Authentication inputs
        nameInput = view.findViewById(R.id.input_name);
        emailInput = view.findViewById(R.id.input_email);
        collegeInput = view.findViewById(R.id.input_college);
        passwordInput = view.findViewById(R.id.input_password);

        // Profile editing inputs
        editNameInput = view.findViewById(R.id.input_edit_name);
        editCollegeInput = view.findViewById(R.id.input_edit_college);

        // Layouts
        authForm = view.findViewById(R.id.auth_form);
        accountPanel = view.findViewById(R.id.account_panel);
        editProfileForm = view.findViewById(R.id.edit_profile_form);

        progress = view.findViewById(R.id.progress_auth);

        // Profile display
        nameText = view.findViewById(R.id.text_name);
        emailText = view.findViewById(R.id.text_email);
        collegeText = view.findViewById(R.id.text_college);
        pointsText = view.findViewById(R.id.text_points);
        avatarText = view.findViewById(R.id.text_avatar);

        // Buttons
        loginButton = view.findViewById(R.id.button_login);
        registerButton = view.findViewById(R.id.button_register);
        resetPasswordButton = view.findViewById(R.id.button_reset_password);
        logoutButton = view.findViewById(R.id.button_logout);
        editProfileButton = view.findViewById(R.id.button_edit_profile);
        saveProfileButton = view.findViewById(R.id.button_save_profile);
        cancelEditButton = view.findViewById(R.id.button_cancel_edit);

        loginButton.setOnClickListener(v -> login());
        registerButton.setOnClickListener(v -> register());
        resetPasswordButton.setOnClickListener(v -> resetPassword());
        logoutButton.setOnClickListener(v -> logout());

        editProfileButton.setOnClickListener(v -> showEditForm());
        saveProfileButton.setOnClickListener(v -> saveProfile());
        cancelEditButton.setOnClickListener(v -> hideEditForm());

        renderCurrentUser();

        return view;
    }

    // Load current authenticated user
    private void renderCurrentUser() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            authForm.setVisibility(View.VISIBLE);
            accountPanel.setVisibility(View.GONE);
            editProfileForm.setVisibility(View.GONE);
            editProfileButton.setVisibility(View.VISIBLE);
            return;
        }

        authForm.setVisibility(View.GONE);
        accountPanel.setVisibility(View.VISIBLE);
        editProfileForm.setVisibility(View.GONE);
        editProfileButton.setVisibility(View.VISIBLE);

        String email = user.getEmail() == null ? "" : user.getEmail();
        emailText.setText(email);

        setLoading(true);

        db.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!isAdded()) return;

                    currentName = getValue(snapshot.getString("name"), DEFAULT_NAME);
                    currentCollege = getValue(snapshot.getString("college"), DEFAULT_COLLEGE);

                    Long storedPoints = snapshot.getLong("ecoPoints");
                    long points = storedPoints == null ? 0L : storedPoints;

                    // Update local session cache
                    saveSession(user, currentName, currentCollege);

                    nameText.setText(currentName);
                    emailText.setText(email);
                    collegeText.setText("College: " + currentCollege);
                    pointsText.setText("Eco points: " + points);

                    updateAvatar(currentName);

                    setLoading(false);
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Unable to load profile: " + friendlyError(e));
                });
    }

    // FR 0.1: Register new account
    private void register() {
        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String college = collegeInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (TextUtils.isEmpty(name)) {
            nameInput.setError("Enter your name");
            return;
        }

        if (!validCredentials(email, password)) return;

        String resolvedCollege = college.isEmpty() ? DEFAULT_COLLEGE : college;

        setLoading(true);

        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();

                    if (user == null) {
                        setLoading(false);
                        toast("Could not create account.");
                        return;
                    }

                    Map<String, Object> profile = new HashMap<>();
                    profile.put("uid", user.getUid());
                    profile.put("name", name);
                    profile.put("email", email);
                    profile.put("college", resolvedCollege);
                    profile.put("ecoPoints", 0L);
                    profile.put("createdAt", Timestamp.now());

                    db.collection("users")
                            .document(user.getUid())
                            .set(profile)
                            .addOnSuccessListener(done -> {
                                if (!isAdded()) return;

                                saveSession(user, name, resolvedCollege);

                                setLoading(false);
                                passwordInput.setText("");
                                renderCurrentUser();

                                toast("Account created successfully.");
                            })
                            .addOnFailureListener(e -> {
                                if (!isAdded()) return;

                                setLoading(false);

                                // Roll back Auth account if Firestore profile creation fails
                                user.delete();

                                toast("Profile could not be saved: " + friendlyError(e));
                            });
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Registration failed: " + friendlyError(e));
                });
    }

    // FR 0.2: Login
    private void login() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (!validCredentials(email, password)) return;

        setLoading(true);

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    passwordInput.setText("");
                    renderCurrentUser();

                    toast("Logged in successfully.");
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Login failed: " + friendlyError(e));
                });
    }

    // FR 0.3: Reset password
    private void resetPassword() {
        String email = emailInput.getText().toString().trim();

        if (TextUtils.isEmpty(email)
                || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email first");
            return;
        }

        setLoading(true);

        auth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (!isAdded()) return;

                    setLoading(false);

                    if (task.isSuccessful()) {
                        toast("Password reset email sent.");
                    } else {
                        toast("Unable to send reset email.");
                    }
                });
    }

    // Show profile editing form
    private void showEditForm() {
        editNameInput.setText(currentName);
        editCollegeInput.setText(
                currentCollege.equals(DEFAULT_COLLEGE) ? "" : currentCollege
        );

        editProfileForm.setVisibility(View.VISIBLE);
        editProfileButton.setVisibility(View.GONE);
    }

    // FR 0.4: Save updated profile
    private void saveProfile() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            toast("Please log in first.");
            return;
        }

        String updatedName = editNameInput.getText().toString().trim();
        String rawCollege = editCollegeInput.getText().toString().trim();

        if (TextUtils.isEmpty(updatedName)) {
            editNameInput.setError("Name cannot be empty");
            return;
        }

        String resolvedCollege = rawCollege.isEmpty() ? DEFAULT_COLLEGE : rawCollege;

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", updatedName);
        updates.put("college", resolvedCollege);

        setLoading(true);

        db.collection("users")
                .document(user.getUid())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;

                    currentName = updatedName;
                    currentCollege = resolvedCollege;

                    saveSession(user, updatedName, resolvedCollege);

                    nameText.setText(updatedName);
                    collegeText.setText("College: " + resolvedCollege);
                    updateAvatar(updatedName);

                    setLoading(false);
                    hideEditForm();

                    toast("Profile updated successfully.");
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Profile update failed: " + friendlyError(e));
                });
    }

    // Cancel editing
    private void hideEditForm() {
        editProfileForm.setVisibility(View.GONE);
        editProfileButton.setVisibility(View.VISIBLE);
    }

    // FR 0.2: Logout
    private void logout() {
        auth.signOut();
        new SessionManager(requireContext()).clearSession();

        nameInput.setText("");
        emailInput.setText("");
        collegeInput.setText("");
        passwordInput.setText("");

        currentName = "";
        currentCollege = "";

        renderCurrentUser();

        toast("Logged out.");
    }

    // Save local session
    private void saveSession(
            FirebaseUser user,
            String name,
            String college) {

        new SessionManager(requireContext())
                .saveUserSession(
                        user.getUid(),
                        name,
                        user.getEmail() == null ? "" : user.getEmail(),
                        college
                );
    }

    // Validate email and password
    private boolean validCredentials(String email, String password) {
        if (TextUtils.isEmpty(email)
                || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return false;
        }

        if (password.length() < 6) {
            passwordInput.setError("Use at least 6 characters");
            return false;
        }

        return true;
    }

    // Update avatar initial
    private void updateAvatar(String name) {
        if (name != null && !name.trim().isEmpty()) {
            avatarText.setText(
                    name.trim().substring(0, 1).toUpperCase(Locale.ROOT)
            );
        } else {
            avatarText.setText("U");
        }
    }

    // Helper methods
    private String getValue(String text, String fallback) {
        return TextUtils.isEmpty(text) ? fallback : text;
    }

    private String friendlyError(Exception e) {
        return e.getLocalizedMessage() == null
                ? "Please try again."
                : e.getLocalizedMessage();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);

        loginButton.setEnabled(!loading);
        registerButton.setEnabled(!loading);
        resetPasswordButton.setEnabled(!loading);
        logoutButton.setEnabled(!loading);
        editProfileButton.setEnabled(!loading);
        saveProfileButton.setEnabled(!loading);
        cancelEditButton.setEnabled(!loading);
    }

    private void toast(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }
}