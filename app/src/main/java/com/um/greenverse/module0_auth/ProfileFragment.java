package com.um.greenverse.module0_auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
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
import com.google.firebase.auth.UserProfileChangeRequest;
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

    private EditText nameInput;
    private EditText emailInput;
    private EditText collegeInput;
    private EditText passwordInput;
    private EditText editNameInput;
    private EditText editCollegeInput;

    private LinearLayout authForm;
    private LinearLayout accountPanel;
    private LinearLayout editProfileForm;

    private ProgressBar progress;

    private TextView nameText;
    private TextView emailText;
    private TextView collegeText;
    private TextView pointsText;
    private TextView avatarText;

    private Button loginButton;
    private Button registerButton;
    private Button resetPasswordButton;
    private Button logoutButton;
    private Button editProfileButton;
    private Button saveProfileButton;
    private Button cancelEditButton;

    private String currentName = "";
    private String currentCollege = "";

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle state
    ) {
        View view = inflater.inflate(
                R.layout.fragment_profile,
                container,
                false
        );

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        nameInput = view.findViewById(R.id.input_name);
        emailInput = view.findViewById(R.id.input_email);
        collegeInput = view.findViewById(R.id.input_college);
        passwordInput = view.findViewById(R.id.input_password);

        editNameInput = view.findViewById(R.id.input_edit_name);
        editCollegeInput = view.findViewById(R.id.input_edit_college);

        authForm = view.findViewById(R.id.auth_form);
        accountPanel = view.findViewById(R.id.account_panel);
        editProfileForm = view.findViewById(R.id.edit_profile_form);
        progress = view.findViewById(R.id.progress_auth);

        nameText = view.findViewById(R.id.text_name);
        emailText = view.findViewById(R.id.text_email);
        collegeText = view.findViewById(R.id.text_college);
        pointsText = view.findViewById(R.id.text_points);
        avatarText = view.findViewById(R.id.text_avatar);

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

    private void renderCurrentUser() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            authForm.setVisibility(View.VISIBLE);
            accountPanel.setVisibility(View.GONE);
            editProfileForm.setVisibility(View.GONE);
            return;
        }

        authForm.setVisibility(View.GONE);
        accountPanel.setVisibility(View.VISIBLE);
        editProfileForm.setVisibility(View.GONE);

        String email = user.getEmail() == null ? "" : user.getEmail();
        emailText.setText(email);
        setLoading(true);

        db.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!isAdded()) return;

                    if (!snapshot.exists()) {
                        createMissingProfile(user);
                        return;
                    }

                    currentName = getValue(
                            snapshot.getString("displayName"),
                            getValue(
                                    snapshot.getString("name"),
                                    getValue(
                                            snapshot.getString("fullName"),
                                            getValue(
                                                    user.getDisplayName(),
                                                    DEFAULT_NAME
                                            )
                                    )
                            )
                    );

                    currentCollege = getValue(
                            snapshot.getString("residentialCollege"),
                            getValue(
                                    snapshot.getString("college"),
                                    DEFAULT_COLLEGE
                            )
                    );

                    Long storedPoints = snapshot.getLong("ecoPoints");
                    long points = storedPoints == null ? 0L : storedPoints;

                    nameText.setText(currentName);
                    emailText.setText(email);
                    collegeText.setText("College: " + currentCollege);
                    pointsText.setText("Eco points: " + points);
                    updateAvatar(currentName);

                    saveSession(user, currentName, currentCollege);
                    setLoading(false);
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Unable to load profile: " + friendlyError(e));
                });
    }

    private void createMissingProfile(FirebaseUser user) {
        String fullName = getValue(user.getDisplayName(), DEFAULT_NAME);
        String email = user.getEmail() == null ? "" : user.getEmail();
        Timestamp now = Timestamp.now();

        Map<String, Object> profile = new HashMap<>();
        profile.put("userId", user.getUid());

        // 保留旧字段，供项目其他模块继续读取。
        profile.put("uid", user.getUid());
        profile.put("name", fullName);
        profile.put("college", DEFAULT_COLLEGE);

        profile.put("fullName", fullName);
        profile.put("displayName", fullName);
        profile.put("email", email);
        profile.put("residentialCollege", DEFAULT_COLLEGE);
        profile.put("faculty", "");
        profile.put("profileImageUrl", "");
        profile.put("ecoPoints", 0L);
        profile.put("role", "student");
        profile.put("createdAt", now);
        profile.put("updatedAt", now);

        db.collection("users")
                .document(user.getUid())
                .set(profile)
                .addOnCompleteListener(task -> {
                    if (!isAdded()) return;

                    if (task.isSuccessful()) {
                        renderCurrentUser();
                    } else {
                        setLoading(false);
                        Exception error = task.getException();
                        toast("Unable to create profile: "
                                + (error == null
                                ? "Please try again."
                                : friendlyError(error)));
                    }
                });
    }

    private void register() {
        String fullName = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String college = collegeInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (TextUtils.isEmpty(fullName)) {
            nameInput.setError("Enter your name");
            return;
        }

        if (!validCredentials(email, password)) return;

        String residentialCollege = college.isEmpty()
                ? DEFAULT_COLLEGE
                : college;

        setLoading(true);

        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();

                    if (user == null) {
                        setLoading(false);
                        toast("Could not create account.");
                        return;
                    }

                    UserProfileChangeRequest request =
                            new UserProfileChangeRequest.Builder()
                                    .setDisplayName(fullName)
                                    .build();

                    user.updateProfile(request)
                            .addOnCompleteListener(profileTask -> {
                                if (!isAdded()) return;

                                if (!profileTask.isSuccessful()) {
                                    rollbackAuthUser(
                                            user,
                                            "Could not save account name."
                                    );
                                    return;
                                }

                                createRegisteredProfile(
                                        user,
                                        fullName,
                                        email,
                                        residentialCollege
                                );
                            });
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Registration failed: " + friendlyError(e));
                });
    }

    private void createRegisteredProfile(
            FirebaseUser user,
            String fullName,
            String email,
            String residentialCollege
    ) {
        Timestamp now = Timestamp.now();

        Map<String, Object> profile = new HashMap<>();
        profile.put("userId", user.getUid());

        // 兼容项目其他模块使用的旧字段。
        profile.put("uid", user.getUid());
        profile.put("name", fullName);
        profile.put("college", residentialCollege);

        // Module 0 用户资料字段。
        profile.put("fullName", fullName);
        profile.put("displayName", fullName);
        profile.put("email", email);
        profile.put("residentialCollege", residentialCollege);
        profile.put("faculty", "");
        profile.put("profileImageUrl", "");
        profile.put("ecoPoints", 0L);
        profile.put("role", "student");
        profile.put("createdAt", now);
        profile.put("updatedAt", now);

        db.collection("users")
                .document(user.getUid())
                .set(profile)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;

                    saveSession(user, fullName, residentialCollege);
                    passwordInput.setText("");
                    setLoading(false);
                    renderCurrentUser();
                    toast("Account created successfully.");
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    rollbackAuthUser(
                            user,
                            "Profile could not be saved: "
                                    + friendlyError(e)
                    );
                });
    }

    private void rollbackAuthUser(FirebaseUser user, String message) {
        user.delete().addOnCompleteListener(task -> {
            if (!isAdded()) return;

            setLoading(false);

            String resultMessage = message;
            if (!task.isSuccessful()) {
                resultMessage += " The authentication account could not be removed.";
            }

            toast(resultMessage);
        });
    }

    private void login() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (!validCredentials(email, password)) return;

        setLoading(true);

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (!isAdded()) return;

                    passwordInput.setText("");
                    setLoading(false);
                    renderCurrentUser();
                    toast("Logged in successfully.");
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Login failed: " + friendlyError(e));
                });
    }

    private void resetPassword() {
        String email = emailInput.getText().toString().trim();

        if (TextUtils.isEmpty(email)
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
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
                        Exception error = task.getException();
                        toast("Unable to send reset email: "
                                + (error == null
                                ? "Please try again."
                                : friendlyError(error)));
                    }
                });
    }

    private void showEditForm() {
        editNameInput.setText(currentName);
        editCollegeInput.setText(
                DEFAULT_COLLEGE.equals(currentCollege) ? "" : currentCollege
        );

        editProfileForm.setVisibility(View.VISIBLE);
        editProfileButton.setVisibility(View.GONE);
    }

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

        String residentialCollege = rawCollege.isEmpty()
                ? DEFAULT_COLLEGE
                : rawCollege;

        Map<String, Object> updates = new HashMap<>();

        updates.put("fullName", updatedName);
        updates.put("displayName", updatedName);

        // 同步旧字段，供项目其他模块使用。
        updates.put("name", updatedName);
        updates.put("residentialCollege", residentialCollege);
        updates.put("college", residentialCollege);

        updates.put("updatedAt", Timestamp.now());

        setLoading(true);

        db.collection("users")
                .document(user.getUid())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    if (!isAdded()) return;

                    UserProfileChangeRequest request =
                            new UserProfileChangeRequest.Builder()
                                    .setDisplayName(updatedName)
                                    .build();

                    user.updateProfile(request)
                            .addOnCompleteListener(profileTask -> {
                                if (!isAdded()) return;

                                currentName = updatedName;
                                currentCollege = residentialCollege;

                                nameText.setText(updatedName);
                                collegeText.setText(
                                        "College: " + residentialCollege
                                );
                                updateAvatar(updatedName);
                                saveSession(
                                        user,
                                        updatedName,
                                        residentialCollege
                                );

                                setLoading(false);
                                hideEditForm();

                                if (profileTask.isSuccessful()) {
                                    toast("Profile updated successfully.");
                                } else {
                                    toast("Profile saved, but account display name could not be updated.");
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    toast("Profile update failed: " + friendlyError(e));
                });
    }

    private void hideEditForm() {
        editProfileForm.setVisibility(View.GONE);
        editProfileButton.setVisibility(View.VISIBLE);
    }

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

    private void saveSession(
            FirebaseUser user,
            String name,
            String college
    ) {
        new SessionManager(requireContext())
                .saveUserSession(
                        user.getUid(),
                        name,
                        user.getEmail() == null ? "" : user.getEmail(),
                        college
                );
    }

    private boolean validCredentials(String email, String password) {
        if (TextUtils.isEmpty(email)
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return false;
        }

        if (password.length() < 6) {
            passwordInput.setError("Use at least 6 characters");
            return false;
        }

        return true;
    }

    private void updateAvatar(String name) {
        if (name != null && !name.trim().isEmpty()) {
            avatarText.setText(
                    name.trim().substring(0, 1).toUpperCase(Locale.ROOT)
            );
        } else {
            avatarText.setText("U");
        }
    }

    private String getValue(String value, String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }

    private String friendlyError(Exception error) {
        return error.getLocalizedMessage() == null
                ? "Please try again."
                : error.getLocalizedMessage();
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
            Toast.makeText(
                    requireContext(),
                    message,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }
}
