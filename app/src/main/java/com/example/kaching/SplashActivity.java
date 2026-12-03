package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Splash screen: shows the logo for 1.5 seconds, then checks session.
 * If logged in, navigates directly to AdminHomeActivity or EmployeeHomeActivity; otherwise opens LoginActivity.
 */
public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        Session.init(this);

        // EVENT: a timer that fires after 1500 milliseconds
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Intent intent;
            if (Session.isLoggedIn(this)) {
                if (Session.isAdmin) {
                    intent = new Intent(SplashActivity.this, AdminHomeActivity.class);
                } else {
                    intent = new Intent(SplashActivity.this, EmployeeHomeActivity.class);
                }
            } else {
                intent = new Intent(SplashActivity.this, LoginActivity.class);
            }
            startActivity(intent);
            finish(); // so pressing Back does not return to the splash
        }, 1500);
    }
}
