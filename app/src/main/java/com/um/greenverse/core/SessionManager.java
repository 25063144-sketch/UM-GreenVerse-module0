
package com.um.greenverse.core;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class SessionManager {

    private static final String PREF_NAME = "UMGreenVerseSession";

    private static final String KEY_UID = "uid";
    private static final String KEY_NAME = "name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_COLLEGE = "college";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // Save user information locally
    public void saveUserSession(String uid, String name, String email) {
        saveUserSession(uid, name, email, "");
    }

    public void saveUserSession(String uid, String name,
                                String email, String college) {

        preferences.edit()
                .putString(KEY_UID, uid)
                .putString(KEY_NAME, name)
                .putString(KEY_EMAIL, email)
                .putString(KEY_COLLEGE, college)
                .apply();
    }

    // Get the currently authenticated user's UID
    public String getUserId() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user != null) {
            return user.getUid();
        }

        return null;
    }

    // Check Firebase Authentication status
    public boolean isLoggedIn() {
        return FirebaseAuth.getInstance().getCurrentUser() != null;
    }

    // Get cached user information
    public String getUserName() {
        return preferences.getString(KEY_NAME, "UM Student");
    }

    public String getUserEmail() {
        return preferences.getString(KEY_EMAIL, "");
    }

    public String getUserCollege() {
        return preferences.getString(KEY_COLLEGE, "UM Campus");
    }

    // Clear local session and sign out
    public void clearSession() {

        FirebaseAuth.getInstance().signOut();

        preferences.edit()
                .clear()
                .apply();
    }
}
