package com.example.kaching;

import androidx.test.platform.app.InstrumentationRegistry;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Lets a test wait for one backend call and then look at the answer. */
final class TestUtil {
    private TestUtil() {}

    /** "Start this call and give it my callback." */
    interface Starter<T> {
        void start(ApiCallback<T> cb);
    }

    static class Result<T> {
        T value;
        String error;     // null = success
        int status;
    }

    /** Runs the call, waits up to 30 s, returns what came back. */
    static <T> Result<T> await(Starter<T> starter) {
        final Result<T> r = new Result<>();
        final CountDownLatch latch = new CountDownLatch(1);
        starter.start(new ApiCallback<T>() {
            @Override public void onSuccess(T v) { r.value = v; latch.countDown(); }
            @Override public void onError(String m, int s) { r.error = m; r.status = s; latch.countDown(); }
        });
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) throw new AssertionError("Timed out waiting for Supabase (30 s)");
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        return r;
    }

    /** Returns the value, or fails the test with the server's message. */
    static <T> T ok(Result<T> r) {
        if (r.error != null) throw new AssertionError("Backend error: " + r.error + " (HTTP " + r.status + ")");
        return r.value;
    }

    static KaChingRepository repo() {
        return KaChingRepository.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
    }

    static Models.Profile login(final KaChingRepository repo, final String email, final String password) {
        return ok(await((ApiCallback<Models.Profile> cb) -> repo.login(email, password, cb)));
    }
}