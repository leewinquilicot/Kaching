package com.example.kaching;

/**
 * Every backend call finishes with one of these two events (always on the main/UI thread,
 * so you can touch views directly inside them).
 *
 * status: HTTP code (400, 401, 403...) or -1 for "no internet / unknown".
 * If status == 401 the session is over -> send the user back to the Login screen.
 */
public interface ApiCallback<T> {
    void onSuccess(T result);
    void onError(String message, int status);
}