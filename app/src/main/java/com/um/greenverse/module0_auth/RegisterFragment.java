package com.um.greenverse.module0_auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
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

import java.util.HashMap;
import java.util.Map;

public class RegisterFragment extends Fragment {

    private static final String DEFAULT_COLLEGE = "UM Campus";

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText nameInput;
    private EditText emailInput;
    private EditText collegeInput;
    private EditText passwordInput;
    private EditText confirmPasswordInput;

    private ProgressBar progress;
    private Button registerButton;
    private TextView loginLink;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle state
    ) {
        View view = inflater.inflate(
                R.layout.fragment_register,
                container,
                false
        );

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        nameInput = view.findViewById(R.id.register_name);
        emailInput = view.findViewById(R.id.register_email);
        collegeInput = view.findViewById(R.id.register_college);
        passwordInput = view.findViewById(R.id.register_password);
        confirmPasswordInput =
                view.findViewById(R.id.register_confirm_password);

        progress = view.findViewById(R.id.register_progress);
        registerButton = view.findViewById(R.id.register_button);
        loginLink = view.findViewById(R.id.open_login);

        registerButton.setOnClickListener(v -> register());
        loginLink.setOnClickListener(v -> openLogin());

        return view;
    }

    private void register() {
        String fullName = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String college = collegeInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String confirmPassword =
                confirmPasswordInput.getText().toString();

        if (TextUtils.isEmpty(fullName)) {
            nameInput.setError("Enter your full name");
            return;
        }

        if (TextUtils.isEmpty(email)
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return;
        }

        if (password.length() < 6) {
            passwordInput.setError("Use at least 6 characters");
            return;
        }

        if (!password.equals(confirmPassword)) {
            confirmPasswordInput.setError("Passwords do not match");
            return;
        }

        String residentialCollege = college.isEmpty()
                ? DEFAULT_COLLEGE
                : college;

        setLoading(true);

        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();

                    if (user == null) {
                        setLoading(false);
                        showMessage("Could not create account.");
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
                                    rollbackUser(
                                            user,
                                            "Could not save account name."
                                    );
                                    return;
                                }

                                saveUserDocument(
                                        user,
                                        fullName,
                                        email,
                                        residentialCollege
                                );
                            });
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    showMessage(
                            "Registration failed: "
                                    + error.getLocalizedMessage()
                    );
                });
    }

    private void saveUserDocument(
            FirebaseUser user,
            String fullName,
            String email,
            String residentialCollege
    ) {
        Timestamp now = Timestamp.now();

        Map<String, Object> profile = new HashMap<>();

        profile.put("userId", user.getUid());

        // Compatibility fields used by existing project modules.
        profile.put("uid", user.getUid());
        profile.put("name", fullName);
        profile.put("college", residentialCollege);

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

                    setLoading(false);
                    Toast.makeText(
                            requireContext(),
                            "Account created successfully.",
                            Toast.LENGTH_SHORT
                    ).show();

                    // Return to the previous screen after registration.
                    requireActivity()
                            .getSupportFragmentManager()
                            .popBackStack();
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;

                    rollbackUser(
                            user,
                            "Could not save profile: "
                                    + error.getLocalizedMessage()
                    );
                });
    }

    private void rollbackUser(FirebaseUser user, String message) {
        user.delete().addOnCompleteListener(task -> {
            if (!isAdded()) return;

            setLoading(false);

            String resultMessage = message;
            if (!task.isSuccessful()) {
                resultMessage +=
                        " The authentication account could not be removed.";
            }

            showMessage(resultMessage);
        });
    }

    private void openLogin() {
        requireActivity()
                .getSupportFragmentManager()
                .popBackStack();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        registerButton.setEnabled(!loading);
        loginLink.setEnabled(!loading);
    }

    private void showMessage(String message) {
        Toast.makeText(
                requireContext(),
                message,
                Toast.LENGTH_LONG
        ).show();
    }
}