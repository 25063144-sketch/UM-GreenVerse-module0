package com.um.greenverse.core;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.Firebase;
import com.google.firebase.auth.FirebaseAuth;

public class SessionManager {
    private static final String PREF_NAME = "UMGreenVerseSession";
    private static final String KEY_UID = "uid";
    private static final String KEY_NAME = "name";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_COLLEGE = "college";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveUserSession(String uid, String name, String email) {
        saveUserSession(uid, name, email, "");
    }

    public void saveUserSession(String uid, String name, String email, String college) {
        preferences.edit().putString(KEY_UID, uid)
                .putString(KEY_NAME, name)
                .putString(KEY_EMAIL, email)
                .putString(KEY_COLLEGE, college)
                .apply();
    }

    public String getUserId() {
        if(FirebaseAuth.getInstance().getCurrentUser() != null) {
            return FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        return preferences.getString(KEY_UID, null);
    }

    public String getUserName() { return preferences.getString(KEY_NAME, "UM Student"); }
    public String getUserEmail() { return preferences.getString(KEY_EMAIL, ""); }
    public String getUserCollege() { return preferences.getString(KEY_COLLEGE, "UM Campus"); }

    public boolean isLoggedIn() {
        return getUserId() != null;
    }

    public void clearSession() {
        FirebaseAuth.getInstance().signOut();
        preferences.edit().clear().apply();
    }
}
