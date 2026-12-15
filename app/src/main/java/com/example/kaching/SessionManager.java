package com.example.kaching;

import android.content.Context;
import android.content.SharedPreferences;

/** this is SessionManager.java, Remembers who is logged in (tokens + basic profile) so the app survives restarts. */
public class SessionManager {

    private static final String PREFS = "kaching_session";
    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- tokens ----
    public void saveTokens(String accessToken, String refreshToken) {
        prefs.edit()
                .putString("access_token", accessToken)
                .putString("refresh_token", refreshToken)
                .apply();
    }

    public String getAccessToken()  { return prefs.getString("access_token", null); }
    public String getRefreshToken() { return prefs.getString("refresh_token", null); }

    // ---- profile ----
    public void saveProfile(Models.Profile p) {
        prefs.edit()
                .putString("user_id", p.id)
                .putString("full_name", p.fullName)
                .putString("email", p.email)
                .putString("role", p.role)
                .apply();
    }

    public String getUserId()   { return prefs.getString("user_id", null); }
    public String getFullName() { return prefs.getString("full_name", ""); }
    public String getEmail()    { return prefs.getString("email", ""); }
    public String getRole()     { return prefs.getString("role", "employee"); }
    public boolean isAdmin()    { return "admin".equals(getRole()); }

    /** "Maria Santos" -> "Maria" (for the "Hi, Maria!" greeting). */
    public String getFirstName() {
        String n = getFullName();
        if (n == null || n.trim().isEmpty()) return "";
        return n.trim().split("\\s+")[0];
    }

    public boolean isLoggedIn() {
        return getAccessToken() != null && getUserId() != null;
    }

    public void clear() {
        prefs.edit().clear().apply();
    }
}