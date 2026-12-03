package com.example.kaching;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

/**
 * Session = who is logged in right now.
 * Persists user state (isLoggedIn, email, fullName, isAdmin) using SharedPreferences.
 */
public class Session {

    private static final String PREF_NAME = "KachingSessionPrefs";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_FULL_NAME = "fullName";
    private static final String KEY_IS_ADMIN = "isAdmin";

    public static String fullName = "Maria Santos";
    public static String email = "maria@kaching.store";
    public static boolean isAdmin = false;   // true = Admin, false = Employee
    private static boolean loggedIn = false;

    // Used to build transaction numbers like KC-20261201-0043
    public static int nextTransactionNumber = 43;

    /** Loads session state from SharedPreferences. */
    public static void init(Context context) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        loggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false);
        email = prefs.getString(KEY_EMAIL, "maria@kaching.store");
        fullName = prefs.getString(KEY_FULL_NAME, "Maria Santos");
        isAdmin = prefs.getBoolean(KEY_IS_ADMIN, false);
    }

    /** Saves logged-in state to SharedPreferences. */
    public static void login(Context context, String userEmail, String name, boolean admin) {
        loggedIn = true;
        email = userEmail;
        fullName = name;
        isAdmin = admin;

        if (context != null) {
            SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit()
                    .putBoolean(KEY_IS_LOGGED_IN, true)
                    .putString(KEY_EMAIL, email)
                    .putString(KEY_FULL_NAME, fullName)
                    .putBoolean(KEY_IS_ADMIN, isAdmin)
                    .apply();
        }
    }

    /** Clears logged-in state from SharedPreferences. */
    public static void logout(Context context) {
        loggedIn = false;
        isAdmin = false;
        email = "";
        fullName = "";

        if (context != null) {
            SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit().clear().apply();
        }
    }

    public static boolean isLoggedIn(Context context) {
        init(context);
        return loggedIn;
    }

    /** Turns 239.5 into "₱239.50" (with commas for big numbers). */
    public static String peso(double amount) {
        return String.format(Locale.US, "₱%,.2f", amount);
    }

    /** Turns 239.5 into "239.50" (no peso sign, used on the receipt). */
    public static String plain(double amount) {
        return String.format(Locale.US, "%,.2f", amount);
    }
}
