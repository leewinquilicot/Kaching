package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

/**
 * Login screen.
 * Persists session state upon successful login.
 */
public class LoginActivity extends AppCompatActivity {

    private boolean passwordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        Session.init(this);

        EditText inputEmail = findViewById(R.id.inputEmail);
        EditText inputPassword = findViewById(R.id.inputPassword);
        ImageButton btnShowPassword = findViewById(R.id.btnShowPassword);
        LinearLayout boxError = findViewById(R.id.boxError);
        TextView txtError = findViewById(R.id.txtError);
        Button btnLogin = findViewById(R.id.btnLogin);

        // EVENT: eye button tapped -> show or hide the password
        btnShowPassword.setOnClickListener(v -> {
            passwordVisible = !passwordVisible;
            if (passwordVisible) {
                inputPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            } else {
                inputPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            }
            inputPassword.setSelection(inputPassword.getText().length()); // keep cursor at the end
        });

        // EVENT: Log in button tapped
        btnLogin.setOnClickListener(v -> {
            String email = inputEmail.getText().toString().trim();
            String password = inputPassword.getText().toString();

            // 1. Check the inputs
            if (email.isEmpty() || password.isEmpty()) {
                txtError.setText("Please enter your email and password.");
                boxError.setVisibility(View.VISIBLE);
                return;
            }
            if (password.length() < 6) {
                txtError.setText("Wrong email or password. Please try again.");
                boxError.setVisibility(View.VISIBLE);
                return;
            }
            boxError.setVisibility(View.GONE);

            // 2. Determine role from email
            String fullName;
            boolean isAdmin;
            if (email.toLowerCase().startsWith("admin")) {
                isAdmin = true;
                fullName = "Carlo Dela Cruz";
            } else {
                isAdmin = false;
                fullName = "Maria Santos";
            }

            // Persist session state
            Session.login(this, email, fullName, isAdmin);

            // 3. Open the home screen that matches the role
            Intent intent;
            if (Session.isAdmin) {
                intent = new Intent(LoginActivity.this, AdminHomeActivity.class);
            } else {
                intent = new Intent(LoginActivity.this, EmployeeHomeActivity.class);
            }
            startActivity(intent);
            finish(); // Back button should not return to Login
        });
        // TEMPORARY TEST - delete before committing
        final KaChingRepository testRepo = KaChingRepository.get(this);
        testRepo.login("keizuri04@gmail.com", "2004joakimaguilar", new ApiCallback<Models.Profile>() {
            @Override public void onSuccess(Models.Profile p) {
                Log.d("KaChing", "Logged in as " + p.fullName + " (" + p.role + ")");
                testRepo.listProducts(null, null, new ApiCallback<List<Models.Product>>() {
                    @Override public void onSuccess(List<Models.Product> list) {
                        Log.d("KaChing", "Products loaded: " + list.size());
                    }
                    @Override public void onError(String message, int status) {
                        Log.e("KaChing", "Products failed: " + message);
                    }
                });
            }
            @Override public void onError(String message, int status) {
                Log.e("KaChing", "Login failed: " + message + " (" + status + ")");
            }
        });
    }
}
