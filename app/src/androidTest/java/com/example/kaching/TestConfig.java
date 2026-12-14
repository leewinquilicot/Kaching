package com.example.kaching;

/**
 * Logins used by the backend tests. These must be REAL accounts in your Supabase project:
 *   - ADMIN    = an active account whose role is 'admin'
 *   - EMPLOYEE = an active account whose role is 'employee'
 *
 * Fill in the two passwords. DO NOT commit this file to GitHub
 * (add it to .gitignore - the instructions explain how).
 */
final class TestConfig {
    private TestConfig() {}

    static final String ADMIN_EMAIL       = "keizuri04@gmail.com";
    static final String ADMIN_PASSWORD    = "2004joakimaguilar";

    static final String EMPLOYEE_EMAIL    = "chimmy17.19@gmail.com";
    static final String EMPLOYEE_PASSWORD = "2004joakimaguilar";
}