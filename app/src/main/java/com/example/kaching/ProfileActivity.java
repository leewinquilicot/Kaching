package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Profile / settings: shows who is logged in, plus Log out. */
public class ProfileActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        // Show the logged-in user's details
        TextView txtName = findViewById(R.id.txtName);
        TextView txtEmail = findViewById(R.id.txtEmail);
        TextView txtRole = findViewById(R.id.txtRole);
        TextView txtInitials = findViewById(R.id.txtInitials);

        txtName.setText(Session.fullName);
        txtEmail.setText(Session.email);
        txtRole.setText(Session.isAdmin ? "Admin" : "Employee");

        // Initials: first letter of each word, e.g. "Maria Santos" -> "MS"
        String initials = "";
        for (String word : Session.fullName.split(" ")) {
            if (!word.isEmpty() && initials.length() < 2) {
                initials = initials + word.charAt(0);
            }
        }
        txtInitials.setText(initials.toUpperCase());

        // EVENT: rows
        findViewById(R.id.rowPassword).setOnClickListener(v ->
                Toast.makeText(this, "Change password (additional feature)", Toast.LENGTH_SHORT).show());
        findViewById(R.id.rowMyTransactions).setOnClickListener(v ->
                startActivity(new Intent(this, SalesHistoryActivity.class)));
        findViewById(R.id.rowStoreInfo).setOnClickListener(v ->
                Toast.makeText(this, "Store info", Toast.LENGTH_SHORT).show());
        findViewById(R.id.rowDiscountRate).setOnClickListener(v ->
                Toast.makeText(this, "Only the Admin can change the discount rate", Toast.LENGTH_SHORT).show());

        // EVENT: Log out -> back to Login and clear every open screen
        findViewById(R.id.rowLogout).setOnClickListener(v -> {
            // TODO Supabase: sign out here
            Session.isAdmin = false;
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }
}
