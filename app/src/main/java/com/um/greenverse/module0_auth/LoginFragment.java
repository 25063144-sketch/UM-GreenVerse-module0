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

import com.google.firebase.auth.FirebaseAuth;
import com.um.greenverse.R;

public class LoginFragment extends Fragment {

    private FirebaseAuth auth;

    private EditText emailInput;
    private EditText passwordInput;
    private ProgressBar progress;
    private Button loginButton;
    private Button resetPasswordButton;
    private TextView registerLink;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle state
    ) {
        View view = inflater.inflate(
                R.layout.fragment_login,
                container,
                false
        );

        auth = FirebaseAuth.getInstance();

        emailInput = view.findViewById(R.id.login_email);
        passwordInput = view.findViewById(R.id.login_password);
        progress = view.findViewById(R.id.login_progress);
        loginButton = view.findViewById(R.id.login_button);
        resetPasswordButton = view.findViewById(R.id.reset_password_button);
        registerLink = view.findViewById(R.id.open_register);

        loginButton.setOnClickListener(v -> login());
        resetPasswordButton.setOnClickListener(v -> resetPassword());
        registerLink.setOnClickListener(v -> openRegister());

        return view;
    }

    private void login() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (TextUtils.isEmpty(email)
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return;
        }

        if (TextUtils.isEmpty(password)) {
            passwordInput.setError("Enter your password");
            return;
        }

        setLoading(true);

        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    if (!isAdded()) return;

                    passwordInput.setText("");
                    setLoading(false);

                    // Return to the existing profile screen after successful login.
                    requireActivity()
                            .getSupportFragmentManager()
                            .popBackStack();

                    Toast.makeText(
                            requireContext(),
                            "Logged in successfully.",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;

                    setLoading(false);
                    Toast.makeText(
                            requireContext(),
                            "Login failed: " + error.getLocalizedMessage(),
                            Toast.LENGTH_LONG
                    ).show();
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
                        Toast.makeText(
                                requireContext(),
                                "Password reset email sent.",
                                Toast.LENGTH_SHORT
                        ).show();
                    } else {
                        Toast.makeText(
                                requireContext(),
                                "Unable to send reset email.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    private void openRegister() {
        requireActivity()
                .getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, new RegisterFragment())
                .addToBackStack(null)
                .commit();
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        loginButton.setEnabled(!loading);
        resetPasswordButton.setEnabled(!loading);
        registerLink.setEnabled(!loading);
    }
}