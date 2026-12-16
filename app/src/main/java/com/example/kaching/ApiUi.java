package com.example.kaching;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

/** One place that decides what to do when a backend call fails. */
public final class ApiUi {
    private ApiUi() {}

    /** 401 = the login is no longer valid -> back to the Login screen. Anything else -> a short message. */
    public static void fail(Activity activity, String message, int status) {
        if (activity == null || activity.isFinishing()) return;
        if (status == 401) {
            KaChingRepository.get(activity).logout();
            Session.logout(activity);
            Intent intent = new Intent(activity, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            activity.startActivity(intent);
            return;
        }
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }
}
