package com.example.kaching;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.content.Context;
import android.os.SystemClock;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Helpers shared by all KaChing tests.
 *
 * The app talks to Supabase with callbacks. Tests are easier to read when each call "waits for the
 * answer", so call() turns a callback into a normal return value.
 *
 * IMPORTANT: always put the result in a typed variable, e.g.
 *      Res<List<Models.Product>> r = call(cb -> repo.listProducts(null, null, cb));
 * (Java needs the typed variable to know what "cb" is.)
 */
final class TestSupport {
    private TestSupport() { }

    /** Everything these tests create starts with this, so it is easy to find and clean up. */
    static final String PREFIX = "ZZ TEST ";

    static final class Res<T> {
        T value;
        String error;
        int status;
        boolean ok;
    }

    interface Call<T> {
        void run(ApiCallback<T> cb);
    }

    static <T> Res<T> call(Call<T> c) {
        final Res<T> r = new Res<>();
        final CountDownLatch latch = new CountDownLatch(1);
        c.run(new ApiCallback<T>() {
            @Override
            public void onSuccess(T v) {
                r.value = v;
                r.ok = true;
                latch.countDown();
            }

            @Override
            public void onError(String message, int status) {
                r.error = message;
                r.status = status;
                latch.countDown();
            }
        });
        try {
            assertTrue("The backend did not answer within 30 seconds "
                    + "(no internet? Supabase project paused?)", latch.await(30, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        return r;
    }

    /** The call must have worked; returns its value. */
    static <T> T ok(Res<T> r) {
        assertTrue("Expected success but the backend said: " + r.error + " (HTTP " + r.status + ")", r.ok);
        return r.value;
    }

    /** The call must have been refused with a readable message. */
    static void refused(Res<?> r, String what) {
        assertFalse("Expected this to be refused, but it worked: " + what, r.ok);
        assertNotNull("The error message is missing for: " + what, r.error);
        assertFalse("The error message is empty for: " + what, r.error.trim().isEmpty());
    }

    // ------------------------------------------------------------ accounts

    static String arg(String key) {
        String v = InstrumentationRegistry.getArguments().getString(key);
        return v == null ? "" : v.trim();
    }

    static Context ctx() {
        return ApplicationProvider.getApplicationContext();
    }

    static KaChingRepository repo() {
        return KaChingRepository.get(ctx());
    }

    static boolean hasAdminLogin() {
        return !arg("adminEmail").isEmpty() && !arg("adminPassword").isEmpty();
    }

    /** Logs in as the test Admin through the real backend. The test is SKIPPED if no login was set up. */
    static Models.Profile loginAdmin() {
        assumeTrue("SKIPPED: add test.admin.email and test.admin.password to local.properties",
                hasAdminLogin());
        final String email = arg("adminEmail");
        final String pass = arg("adminPassword");
        Res<Models.Profile> r = call(cb -> repo().login(email, pass, cb));
        return ok(r);
    }

    // ------------------------------------------------- throw-away accounts

    /** A temporary account made through the same backend flow as the app's "Add account" button. */
    static final class Account {
        String id;
        String email;
        String password;
        String name;
        String role;
    }

    /**
     * The Admin must be logged in. Creates a "ZZ TEST" account (role = "employee" or "admin").
     * The test is SKIPPED if Supabase still asks for email confirmation.
     */
    static Account createAccount(final String role) {
        String stamp = String.valueOf(System.currentTimeMillis());
        final Account a = new Account();
        a.role = role;
        a.email = "zz.test." + role + "." + stamp + "@example.com";
        a.password = "Test-" + stamp;
        a.name = PREFIX + role + " " + stamp.substring(stamp.length() - 5);

        Res<Boolean> r = call(cb -> repo().createAccount(a.name, a.email, a.password, role, cb));
        boolean canLogIn = ok(r);
        assumeTrue("SKIPPED: turn OFF 'Confirm email' in Supabase (Authentication settings)", canLogIn);

        Res<List<Models.Profile>> users = call(cb -> repo().listUsers(cb));
        for (Models.Profile p : ok(users)) {
            if (a.email.equalsIgnoreCase(p.email)) a.id = p.id;
        }
        assertNotNull("The new account is missing from the user list", a.id);
        return a;
    }

    /** Switches an account off (the Admin must be logged in). Test accounts are removed later with SQL. */
    static void deactivate(final String userId) {
        if (userId == null) return;
        Res<Models.Profile> r = call(cb -> repo().setUserActive(userId, false, cb));
    }

    // ------------------------------------------------------------- waiting

    /** Tries a check again and again until it passes (the screen loads data from the internet). */
    static void eventually(long timeoutMs, Runnable check) {
        long end = SystemClock.uptimeMillis() + timeoutMs;
        Throwable last = null;
        while (SystemClock.uptimeMillis() < end) {
            try {
                check.run();
                return;
            } catch (Throwable t) {
                last = t;
            }
            SystemClock.sleep(300);
        }
        throw new AssertionError("Still not true after " + (timeoutMs / 1000) + " seconds. Last problem: " + last, last);
    }
}
