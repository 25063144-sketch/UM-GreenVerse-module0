package com.um.greenverse.module0_auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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

/** Module 0: account registration, authentication, profile display and logout. */
public class ProfileFragment extends Fragment {
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private EditText nameInput, emailInput, collegeInput, passwordInput;
    private LinearLayout authForm, accountPanel;
    private ProgressBar progress;
    private TextView nameText, emailText, collegeText, pointsText, avatarText;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle state) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);
        nameInput = view.findViewById(R.id.input_name);
        emailInput = view.findViewById(R.id.input_email);
        collegeInput = view.findViewById(R.id.input_college);
        passwordInput = view.findViewById(R.id.input_password);
        authForm = view.findViewById(R.id.auth_form);
        accountPanel = view.findViewById(R.id.account_panel);
        progress = view.findViewById(R.id.progress_auth);
        nameText = view.findViewById(R.id.text_name);
        emailText = view.findViewById(R.id.text_email);
        collegeText = view.findViewById(R.id.text_college);
        pointsText = view.findViewById(R.id.text_points);
        avatarText = view.findViewById(R.id.text_avatar);
        view.findViewById(R.id.button_login).setOnClickListener(v -> login());
        view.findViewById(R.id.button_register).setOnClickListener(v -> register());
        view.findViewById(R.id.button_reset_password).setOnClickListener(v -> resetPassword());
        view.findViewById(R.id.button_logout).setOnClickListener(v -> logout());
        renderCurrentUser();
        return view;
    }

    private void renderCurrentUser() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            authForm.setVisibility(View.VISIBLE);
            accountPanel.setVisibility(View.GONE);
            return;
        }
        authForm.setVisibility(View.GONE);
        accountPanel.setVisibility(View.VISIBLE);
        emailText.setText(user.getEmail() == null ? "" : user.getEmail());
        db.collection("users").document(user.getUid()).get().addOnSuccessListener(snapshot -> {
            String name = value(snapshot.getString("name"), "UM Student");
            String college = value(snapshot.getString("college"), "UM Campus");
            Long storedPoints = snapshot.getLong("ecoPoints");
            long points = storedPoints == null ? 0L : storedPoints;
            saveSession(user, name, college);
            nameText.setText(name);
            collegeText.setText("College: " + college);
            pointsText.setText("Eco points: " + points);
            avatarText.setText(name.substring(0, 1).toUpperCase(Locale.ROOT));
        }).addOnFailureListener(e -> {
            SessionManager session = new SessionManager(requireContext());
            nameText.setText(session.getUserName());
            collegeText.setText("College: " + session.getUserCollege());
            pointsText.setText("Eco points: unavailable");
        });
    }

    private void login() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        if (!validCredentials(email, password)) return;
        setLoading(true);
        auth.signInWithEmailAndPassword(email, password).addOnSuccessListener(result -> {
            setLoading(false);
            renderCurrentUser();
            toast("Logged in successfully.");
        }).addOnFailureListener(e -> {
            setLoading(false);
            toast("Login failed: " + friendlyError(e));
        });
    }

    private void register() {
        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String college = collegeInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        if (TextUtils.isEmpty(name)) { nameInput.setError("Enter your name"); return; }
        if (!validCredentials(email, password)) return;
        setLoading(true);
        auth.createUserWithEmailAndPassword(email, password).addOnSuccessListener(result -> {
            FirebaseUser user = result.getUser();
            if (user == null) { setLoading(false); toast("Could not create account."); return; }
            Map<String, Object> profile = new HashMap<>();
            profile.put("uid", user.getUid());
            profile.put("name", name);
            profile.put("email", email);
            profile.put("college", college);
            profile.put("ecoPoints", 0L);
            profile.put("createdAt", Timestamp.now());
            db.collection("users").document(user.getUid()).set(profile).addOnSuccessListener(done -> {
                saveSession(user, name, college);
                setLoading(false);
                renderCurrentUser();
                toast("Account created successfully.");
            }).addOnFailureListener(e -> {
                setLoading(false);
                toast("Profile could not be saved: " + friendlyError(e));
            });
        }).addOnFailureListener(e -> {
            setLoading(false);
            toast("Registration failed: " + friendlyError(e));
        });
    }

    private void resetPassword() {
        String email = emailInput.getText().toString().trim();
        if (TextUtils.isEmpty(email) || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email first"); return;
        }
        setLoading(true);
        auth.sendPasswordResetEmail(email).addOnCompleteListener(task -> {
            setLoading(false);
            toast(task.isSuccessful() ? "Password reset email sent." : "Unable to send reset email.");
        });
    }

    private void logout() {
        auth.signOut();
        new SessionManager(requireContext()).clearSession();
        nameInput.setText(""); emailInput.setText(""); collegeInput.setText(""); passwordInput.setText("");
        renderCurrentUser();
        toast("Logged out.");
    }

    private void saveSession(FirebaseUser user, String name, String college) {
        new SessionManager(requireContext()).saveUserSession(user.getUid(), name,
                user.getEmail() == null ? "" : user.getEmail(), college);
    }

    private boolean validCredentials(String email, String password) {
        if (TextUtils.isEmpty(email) || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email"); return false;
        }
        if (password.length() < 6) { passwordInput.setError("Use at least 6 characters"); return false; }
        return true;
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        authForm.setEnabled(!loading);
    }

    private String value(String text, String fallback) { return TextUtils.isEmpty(text) ? fallback : text; }
    private String friendlyError(Exception e) { return e.getLocalizedMessage() == null ? "Please try again." : e.getLocalizedMessage(); }
    private void toast(String message) { if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show(); }
}
