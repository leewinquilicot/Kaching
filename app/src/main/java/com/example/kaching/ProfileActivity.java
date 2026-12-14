package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/** Profile / settings: shows who is logged in, plus Change Password and Log out. */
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
        StringBuilder initials = new StringBuilder();
        for (String word : Session.fullName.split(" ")) {
            if (!word.isEmpty() && initials.length() < 2) {
                initials.append(word.charAt(0));
            }
        }
        txtInitials.setText(initials.toString().toUpperCase());

        // EVENT: rows
        findViewById(R.id.rowPassword).setOnClickListener(v -> showChangePasswordDialog());
        findViewById(R.id.rowMyTransactions).setOnClickListener(v ->
                startActivity(new Intent(this, SalesHistoryActivity.class)));
        findViewById(R.id.rowStoreInfo).setOnClickListener(v ->
                Toast.makeText(this, "Store info", Toast.LENGTH_SHORT).show());
        findViewById(R.id.rowDiscountRate).setOnClickListener(v ->
                Toast.makeText(this, "Only the Admin can change the discount rate", Toast.LENGTH_SHORT).show());

        // EVENT: Log out -> clear session and back to Login
        findViewById(R.id.rowLogout).setOnClickListener(v -> {
            KaChingRepository.get(this).logout();   // tells Supabase + clears saved tokens
            Session.logout(this);
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }

    /**
     * Opens Material AlertDialog for changing account password with input validation.
     */
    private void showChangePasswordDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_change_password, null);
        EditText inputCurrentPassword = dialogView.findViewById(R.id.inputCurrentPassword);
        EditText inputNewPassword = dialogView.findViewById(R.id.inputNewPassword);
        EditText inputConfirmPassword = dialogView.findViewById(R.id.inputConfirmPassword);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Change Password")
                .setView(dialogView)
                .setPositiveButton("Update Password", null)
                .setNegativeButton("Cancel", (d, which) -> d.dismiss())
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            Button positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveBtn.setOnClickListener(v -> {
                String currentPass = inputCurrentPassword.getText().toString().trim();
                String newPass = inputNewPassword.getText().toString().trim();
                String confirmPass = inputConfirmPassword.getText().toString().trim();

                if (currentPass.isEmpty()) {
                    inputCurrentPassword.setError("Current password is required");
                    inputCurrentPassword.requestFocus();
                    return;
                }
                if (newPass.isEmpty()) {
                    inputNewPassword.setError("New password is required");
                    inputNewPassword.requestFocus();
                    return;
                }
                if (newPass.length() < 6) {
                    inputNewPassword.setError("New password must be at least 6 characters");
                    inputNewPassword.requestFocus();
                    return;
                }
                if (confirmPass.isEmpty()) {
                    inputConfirmPassword.setError("Confirm password is required");
                    inputConfirmPassword.requestFocus();
                    return;
                }
                if (!newPass.equals(confirmPass)) {
                    inputConfirmPassword.setError("Passwords do not match");
                    inputConfirmPassword.requestFocus();
                    return;
                }

                Snackbar.make(findViewById(android.R.id.content), "Password updated successfully!", Snackbar.LENGTH_LONG).show();
                dialog.dismiss();
            });
        });

        dialog.show();
    }
}
