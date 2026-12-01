package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Login screen.
 *
 * FOR NOW (UI stage): any email + a password with 6 or more characters works.
 *   - An email that starts with "admin"  -> opens the Admin home
 *   - Any other email                    -> opens the Employee home
 *
 * LATER: replace the part marked "TODO Supabase" with a real Supabase Auth call.
 */
public class LoginActivity extends AppCompatActivity {

    private boolean passwordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        UiHelper.fitSystemBars(this); // keep content below the status bar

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

            // 2. TODO Supabase: send email + password to Supabase Auth here,
            //    then read the user's role from the "profiles" table.
            //    For now we decide the role from the email.
            Session.email = email;
            if (email.toLowerCase().startsWith("admin")) {
                Session.isAdmin = true;
                Session.fullName = "Carlo Dela Cruz";
            } else {
                Session.isAdmin = false;
                Session.fullName = "Maria Santos";
            }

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
    }
}
