package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import android.text.InputType;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/** Profile / settings: shows who is logged in, plus Change Password and Log out. */
public class ProfileActivity extends AppCompatActivity {

    private KaChingRepository repo;
    private Models.StoreSettings settings = new Models.StoreSettings();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        repo = KaChingRepository.get(this);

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
        findViewById(R.id.rowStoreInfo).setOnClickListener(v -> {
            if (Session.isAdmin) showStoreInfoDialog();
            else Toast.makeText(this, "Only the Admin can edit the store info", Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.rowDiscountRate).setOnClickListener(v -> {
            if (Session.isAdmin) showDiscountDialog();
            else Toast.makeText(this, "Only the Admin can change the discount rate", Toast.LENGTH_SHORT).show();
        });
        loadSettings();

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

                positiveBtn.setEnabled(false);
                // 1) check the current password by logging in with it, 2) set the new one
                repo.login(Session.email, currentPass, new ApiCallback<Models.Profile>() {
                    @Override
                    public void onSuccess(Models.Profile p) {
                        repo.changePassword(newPass, new ApiCallback<Void>() {
                            @Override
                            public void onSuccess(Void r) {
                                Snackbar.make(findViewById(android.R.id.content), "Password updated successfully!", Snackbar.LENGTH_LONG).show();
                                dialog.dismiss();
                            }

                            @Override
                            public void onError(String message, int status) {
                                positiveBtn.setEnabled(true);
                                ApiUi.fail(ProfileActivity.this, message, status);
                            }
                        });
                    }

                    @Override
                    public void onError(String message, int status) {
                        positiveBtn.setEnabled(true);
                        inputCurrentPassword.setError("Current password is incorrect");
                        inputCurrentPassword.requestFocus();
                    }
                });
            });
        });

        dialog.show();
    }

    // ============================================================ STORE SETTINGS

    /** Shows the branch name and SC/PWD discount rate saved in the database. */
    private void loadSettings() {
        repo.getSettings(new ApiCallback<Models.StoreSettings>() {
            @Override
            public void onSuccess(Models.StoreSettings s) {
                if (isFinishing()) return;
                settings = s;
                String branch = (s.storeBranch == null || s.storeBranch.trim().isEmpty()) ? s.storeName : s.storeBranch;
                ((TextView) findViewById(R.id.txtBranch)).setText(branch);
                ((TextView) findViewById(R.id.txtDiscountRate)).setText(Math.round(s.scPwdRate * 100) + "%");
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(ProfileActivity.this, message, status);
            }
        });
    }

    private EditText dialogField(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setSingleLine(true);
        return e;
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        return box;
    }

    /** Admin: edit store name, branch and address (saved in the settings table). */
    private void showStoreInfoDialog() {
        LinearLayout box = dialogBox();
        EditText name = dialogField("Store name", settings.storeName);
        EditText branch = dialogField("Branch", settings.storeBranch);
        EditText address = dialogField("Address", settings.storeAddress);
        box.addView(name);
        box.addView(branch);
        box.addView(address);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Store info")
                .setView(box)
                .setPositiveButton("Save", (d, which) -> saveSettings(
                        new String[]{"store_name", "store_branch", "store_address"},
                        new String[]{name.getText().toString().trim(), branch.getText().toString().trim(),
                                address.getText().toString().trim()}, 0))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Saves the settings one after another, then refreshes the screen. */
    private void saveSettings(String[] keys, String[] values, int i) {
        if (i >= keys.length) {
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            loadSettings();
            return;
        }
        repo.updateSetting(keys[i], values[i], new ApiCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean ok) {
                if (ok == null || !ok) {
                    Toast.makeText(ProfileActivity.this,
                            "Setting '" + keys[i] + "' was not found. Run supabase/04_seed.sql first.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                saveSettings(keys, values, i + 1);
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(ProfileActivity.this, message, status);
            }
        });
    }

    /** Admin: change the Senior / PWD discount percentage. */
    private void showDiscountDialog() {
        LinearLayout box = dialogBox();
        EditText percent = dialogField("Discount %", String.valueOf(Math.round(settings.scPwdRate * 100)));
        percent.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        box.addView(percent);

        new MaterialAlertDialogBuilder(this)
                .setTitle("SC / PWD discount rate (%)")
                .setView(box)
                .setPositiveButton("Save", (d, which) -> {
                    double pct;
                    try {
                        pct = Double.parseDouble(percent.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "Enter a number from 0 to 100", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (pct < 0 || pct > 100) {
                        Toast.makeText(this, "Enter a number from 0 to 100", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    repo.updateDiscountRate(pct / 100.0, new ApiCallback<Boolean>() {
                        @Override
                        public void onSuccess(Boolean ok) {
                            Toast.makeText(ProfileActivity.this, "Discount rate saved", Toast.LENGTH_SHORT).show();
                            loadSettings();
                        }

                        @Override
                        public void onError(String message, int status) {
                            ApiUi.fail(ProfileActivity.this, message, status);
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
