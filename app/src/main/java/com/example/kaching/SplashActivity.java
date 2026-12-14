package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

/**
 * First screen. After 1.5 seconds it decides where to go:
 *  - not logged in            -> Login
 *  - logged in                -> asks the database again who this is (role / still active?)
 *                                then opens the Admin or the Employee home
 */
public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        Session.init(this);

        // EVENT: a timer that fires after 1500 milliseconds
        new Handler(Looper.getMainLooper()).postDelayed(this::route, 1500);
    }

    private void route() {
        if (isFinishing()) return;

        if (!Session.isLoggedIn(this)) {
            open(LoginActivity.class);
            return;
        }

        // Check with the database: was this account deactivated? did its role change?
        KaChingRepository.get(this).refreshProfile(new ApiCallback<Models.Profile>() {
            @Override
            public void onSuccess(Models.Profile p) {
                if (isFinishing()) return;
                boolean admin = p.isAdmin();
                Session.login(SplashActivity.this, p.email, p.fullName, admin);
                open(admin ? AdminHomeActivity.class : EmployeeHomeActivity.class);
            }

            @Override
            public void onError(String message, int status) {
                if (isFinishing()) return;
                if (status == 401 || status == 403 || status == 404) {
                    // the login is no longer valid (deactivated, deleted or signed out) -> log in again
                    KaChingRepository.get(SplashActivity.this).logout();
                    Session.logout(SplashActivity.this);
                    open(LoginActivity.class);
                } else {
                    // no internet or the server is busy: keep the saved login and carry on
                    open(Session.isAdmin ? AdminHomeActivity.class : EmployeeHomeActivity.class);
                }
            }
        });
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(SplashActivity.this, screen));
        finish(); // so pressing Back does not return to the splash
    }
}
