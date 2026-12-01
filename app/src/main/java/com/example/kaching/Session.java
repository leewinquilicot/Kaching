package com.example.kaching;

import java.util.Locale;

/**
 * Session = who is logged in right now.
 *
 * These are simple "static" variables, so every screen can read them
 * (example: Session.fullName). The values only live in memory while the
 * app is open. Later, when Supabase login is added, fill these in from
 * the "profiles" table after a successful login.
 */
public class Session {

    public static String fullName = "Maria Santos";
    public static String email = "maria@kaching.store";
    public static boolean isAdmin = false;   // true = Admin, false = Employee

    // Used to build transaction numbers like KC-20261201-0043
    public static int nextTransactionNumber = 43;

    /** Turns 239.5 into "₱239.50" (with commas for big numbers). */
    public static String peso(double amount) {
        return String.format(Locale.US, "₱%,.2f", amount);
    }

    /** Turns 239.5 into "239.50" (no peso sign, used on the receipt). */
    public static String plain(double amount) {
        return String.format(Locale.US, "%,.2f", amount);
    }
}
