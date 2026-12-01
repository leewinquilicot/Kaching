package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

/** Splash screen: shows the logo for 1.5 seconds, then opens Login. */
public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        // EVENT: a timer that fires after 1500 milliseconds
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            startActivity(new Intent(SplashActivity.this, LoginActivity.class));
            finish(); // so pressing Back on Login does not return to the splash
        }, 1500);
    }
}
