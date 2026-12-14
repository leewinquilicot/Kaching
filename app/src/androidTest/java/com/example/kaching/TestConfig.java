package com.example.kaching;

import androidx.test.platform.app.InstrumentationRegistry;

/**
 * Logins used by the backend tests. NOTHING SECRET IS WRITTEN IN THIS FILE.
 *
 * The values are read from local.properties (a file that is NOT uploaded to GitHub) through
 * app/build.gradle.kts, using these four lines:
 *
 *     test.admin.email=...
 *     test.admin.password=...
 *     test.employee.email=...
 *     test.employee.password=...
 *
 *   - ADMIN    = an active account whose role is 'admin'
 *   - EMPLOYEE = an active account whose role is 'employee'
 */
final class TestConfig {
    private TestConfig() { }

    static final String ADMIN_EMAIL       = arg("adminEmail");
    static final String ADMIN_PASSWORD    = arg("adminPassword");

    static final String EMPLOYEE_EMAIL    = arg("employeeEmail");
    static final String EMPLOYEE_PASSWORD = arg("employeePassword");

    private static String arg(String key) {
        String v = InstrumentationRegistry.getArguments().getString(key);
        return v == null ? "" : v.trim();
    }
}
