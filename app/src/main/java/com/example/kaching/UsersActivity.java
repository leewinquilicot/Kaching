package com.example.kaching;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.text.InputType;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * this is UserActivty.java, User accounts (Admin). Allows Admin to manage user roles (Admin vs Employee)
 * and toggle account active/deactivated status via a Material BottomSheet.
 */
public class UsersActivity extends AppCompatActivity {

    private KaChingRepository repo;
    private LinearLayout layoutUsersList;
    private TextView txtSubtitle;

    private final List<UserAccount> allUsers = new ArrayList<>();
    private final List<UserAccount> displayedUsers = new ArrayList<>();
    private String currentFilter = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_users);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        layoutUsersList = findViewById(R.id.layoutUsersList);
        txtSubtitle = findViewById(R.id.txtSubtitle);

        repo = KaChingRepository.get(this);

        // EVENT: green + button -> create a new account
        findViewById(R.id.btnAddUser).setOnClickListener(v -> showAddAccountDialog());

        // Filter chips setup
        setupFilterChips();

        // Render initial user list
        filterAndRenderUsers();
    }

    /** Reload every time we come back. */
    @Override
    protected void onResume() {
        super.onResume();
        loadUsers();
    }

    /** All accounts come from the profiles table (Admin can read everyone). */
    private void loadUsers() {
        repo.listUsers(new ApiCallback<>() {
            @Override
            public void onSuccess(List<Models.Profile> list) {
                if (isFinishing()) return;
                allUsers.clear();
                if (list != null) {
                    for (Models.Profile p : list) {
                        String name = (p.fullName == null || p.fullName.trim().isEmpty()) ? p.email : p.fullName;
                        allUsers.add(new UserAccount(p.id, name, Objects.requireNonNullElse(p.email, ""),
                                p.initials(), p.isAdmin() ? "Admin" : "Employee", p.isActive));
                    }
                }
                filterAndRenderUsers();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(UsersActivity.this, message, status);
            }
        });
    }

    private void setupFilterChips() {
        TextView[] chips = {findViewById(R.id.chip0), findViewById(R.id.chip1), findViewById(R.id.chip2), findViewById(R.id.chip3)};
        IntStream.range(0, chips.length).forEach(index -> chips[index].setOnClickListener(v -> {
            UiHelper.selectChip(chips, index);
            currentFilter = chips[index].getText().toString();
            filterAndRenderUsers();
        }));
    }

    private void filterAndRenderUsers() {
        displayedUsers.clear();
        int totalCount = allUsers.size();
        int deactivatedCount = (int) allUsers.stream().filter(u -> !u.isActive()).count();

        for (UserAccount user : allUsers) {

            switch (currentFilter.toLowerCase(Locale.ROOT)) {
                case "all":
                    displayedUsers.add(user);
                    break;
                case "admins":
                    if ("Admin".equalsIgnoreCase(user.getRole())) displayedUsers.add(user);
                    break;
                case "employees":
                    if ("Employee".equalsIgnoreCase(user.getRole())) displayedUsers.add(user);
                    break;
                case "deactivated":
                    if (!user.isActive()) displayedUsers.add(user);
                    break;
            }
        }

        if (txtSubtitle != null) {
            txtSubtitle.setText(getString(R.string.accounts_summary, totalCount, deactivatedCount));
        }

        renderUserList();
    }

    private void renderUserList() {
        if (layoutUsersList == null) return;
        layoutUsersList.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(this);
        for (UserAccount user : displayedUsers) {
            View row = inflater.inflate(R.layout.item_user_row, layoutUsersList, false);

            TextView txtInitials = row.findViewById(R.id.txtUserInitials);
            TextView txtName = row.findViewById(R.id.txtUserName);
            TextView txtRoleBadge = row.findViewById(R.id.txtUserRoleBadge);
            TextView txtEmail = row.findViewById(R.id.txtUserEmail);
            MaterialSwitch switchStatus = row.findViewById(R.id.switchUserStatus);

            txtInitials.setText(user.getInitials());
            txtName.setText(user.getName());
            styleRoleBadge(txtRoleBadge, user.getRole(), txtInitials);

            String emailDisplay = user.getEmail();
            if (!user.isActive()) {
                emailDisplay += " · Deactivated";
            }
            txtEmail.setText(emailDisplay);

            row.setAlpha(user.isActive() ? 1f : 0.6f);

            boolean self = isSelf(user);
            switchStatus.setOnCheckedChangeListener(null);
            switchStatus.setChecked(user.isActive());
            switchStatus.setEnabled(!self);
            if (!self) {
                switchStatus.setOnCheckedChangeListener((buttonView, isChecked) ->
                        repo.setUserActive(user.getId(), isChecked, new ApiCallback<>() {
                            @Override
                            public void onSuccess(Models.Profile p) {
                                user.setActive(isChecked);
                                Toast.makeText(UsersActivity.this,
                                        user.getName() + (isChecked ? " activated" : " deactivated"),
                                        Toast.LENGTH_SHORT).show();
                                filterAndRenderUsers();
                            }

                            @Override
                            public void onError(String message, int status) {
                                ApiUi.fail(UsersActivity.this, message, status);
                                loadUsers(); // put the switch back to what the database says
                            }
                        }));
            }

            // Tapping row opens bottom sheet to manage role and status
            row.setOnClickListener(v -> showManageUserBottomSheet(user));

            layoutUsersList.addView(row);
        }
    }

    private boolean isSelf(UserAccount user) {
        String currentId = repo.session().getUserId();
        return Objects.equals(currentId, user.getId());
    }

    private void styleRoleBadge(TextView badge, String role, TextView initialsView) {
        badge.setText(role);
        if ("Admin".equalsIgnoreCase(role)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.orange_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.orange_text));

            initialsView.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.orange_tint));
            initialsView.setTextColor(ContextCompat.getColor(this, R.color.orange_text));
        } else {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.bg));
            badge.setTextColor(ContextCompat.getColor(this, R.color.muted));

            initialsView.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_tint));
            initialsView.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
        }
    }

    /**
     * Opens Material BottomSheet allowing Admin to switch role and toggle status.
     */
    private void showManageUserBottomSheet(UserAccount user) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(
                R.layout.bottom_sheet_manage_user, findViewById(android.R.id.content), false);
        dialog.setContentView(sheetView);

        TextView txtSheetName = sheetView.findViewById(R.id.txtSheetUserName);
        TextView txtSheetEmail = sheetView.findViewById(R.id.txtSheetUserEmail);
        ImageButton btnClose = sheetView.findViewById(R.id.btnCloseSheet);

        TextView chipEmployee = sheetView.findViewById(R.id.chipRoleEmployee);
        TextView chipAdmin = sheetView.findViewById(R.id.chipRoleAdmin);

        MaterialSwitch switchSheetStatus = sheetView.findViewById(R.id.switchSheetStatus);
        TextView txtStatusHint = sheetView.findViewById(R.id.txtStatusHint);
        Button btnSaveUser = sheetView.findViewById(R.id.btnSaveUser);

        if (txtSheetName != null) txtSheetName.setText(user.getName());
        if (txtSheetEmail != null) txtSheetEmail.setText(user.getEmail());
        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());

        final String[] selectedRole = {user.getRole()};
        TextView[] roleChips = {chipEmployee, chipAdmin};

        if ("Admin".equalsIgnoreCase(user.getRole())) {
            UiHelper.selectTab(roleChips, 1);
        } else {
            UiHelper.selectTab(roleChips, 0);
        }

        final boolean self = isSelf(user);

        chipEmployee.setEnabled(!self);
        chipEmployee.setOnClickListener(v -> {
            if (self) {
                Toast.makeText(this, "You cannot change your own role", Toast.LENGTH_SHORT).show();
                return;
            }
            UiHelper.selectTab(roleChips, 0);
            selectedRole[0] = "Employee";
        });

        chipAdmin.setOnClickListener(v -> {
            UiHelper.selectTab(roleChips, 1);
            selectedRole[0] = "Admin";
        });

        if (switchSheetStatus != null) {
            switchSheetStatus.setChecked(user.isActive());
            switchSheetStatus.setEnabled(!self);
            if (self && txtStatusHint != null) {
                txtStatusHint.setText(R.string.cannot_modify_own_account);
            }
            switchSheetStatus.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (txtStatusHint != null && !self) {
                    txtStatusHint.setText(isChecked ? "Active account can log in" : "Deactivated account cannot log in");
                }
            });
        }

        if (btnSaveUser != null) {
            btnSaveUser.setEnabled(!self);
            btnSaveUser.setOnClickListener(v -> {
                final boolean activeState = switchSheetStatus != null && switchSheetStatus.isChecked();
                final String newRole = "Admin".equalsIgnoreCase(selectedRole[0]) ? "admin" : "employee";
                if (self && (!activeState || !"admin".equals(newRole))) {
                    Toast.makeText(this, R.string.cannot_modify_own_account, Toast.LENGTH_SHORT).show();
                    return;
                }
                btnSaveUser.setEnabled(false);
                repo.setUserRole(user.getId(), newRole, new ApiCallback<>() {
                    @Override
                    public void onSuccess(Models.Profile p1) {
                        repo.setUserActive(user.getId(), activeState, new ApiCallback<>() {
                            @Override
                            public void onSuccess(Models.Profile p2) {
                                Toast.makeText(UsersActivity.this, "Updated " + user.getName()
                                        + " (" + ("admin".equals(newRole) ? "Admin" : "Employee") + ", "
                                        + (activeState ? "Active" : "Deactivated") + ")", Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                                loadUsers();
                            }

                            @Override
                            public void onError(String message, int status) {
                                btnSaveUser.setEnabled(true);
                                ApiUi.fail(UsersActivity.this, message, status);
                            }
                        });
                    }

                    @Override
                    public void onError(String message, int status) {
                        btnSaveUser.setEnabled(true);
                        ApiUi.fail(UsersActivity.this, message, status);
                    }
                });
            });
        }

        dialog.show();
    }

    // ============================================================ ADD ACCOUNT

    /** Admin: create a new Employee or Admin account (saved in Supabase, no dashboard needed). */
    private void showAddAccountDialog() {
        float d = getResources().getDisplayMetrics().density;
        int pad = Math.round(20 * d);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, Math.round(8 * d), pad, 0);

        final EditText inputName = new EditText(this);
        inputName.setHint("Full name");
        inputName.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(inputName);

        final EditText inputEmail = new EditText(this);
        inputEmail.setHint("Email");
        inputEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        box.addView(inputEmail);

        final EditText inputPassword = new EditText(this);
        inputPassword.setHint("Password (at least 6 characters)");
        inputPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(inputPassword);

        final RadioGroup roleGroup = new RadioGroup(this);
        roleGroup.setOrientation(RadioGroup.HORIZONTAL);
        roleGroup.setPadding(0, Math.round(12 * d), 0, 0);
        final RadioButton rbEmployee = new RadioButton(this);
        rbEmployee.setText(R.string.role_employee);
        rbEmployee.setId(View.generateViewId());
        final RadioButton rbAdmin = new RadioButton(this);
        rbAdmin.setText(R.string.role_admin);
        rbAdmin.setId(View.generateViewId());
        roleGroup.addView(rbEmployee);
        roleGroup.addView(rbAdmin);
        rbEmployee.setChecked(true);
        box.addView(roleGroup);

        final AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("New account")
                .setView(box)
                .setPositiveButton("Create account", null)   // set below so the dialog stays open on mistakes
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(di -> {
            final Button btnCreate = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btnCreate.setOnClickListener(v -> {
                final String name = inputName.getText().toString().trim();
                final String email = inputEmail.getText().toString().trim();
                final String password = inputPassword.getText().toString();
                final String role = rbAdmin.isChecked() ? "admin" : "employee";

                if (name.isEmpty()) {
                    inputName.setError("Enter the full name");
                    return;
                }
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    inputEmail.setError("Enter a valid email");
                    return;
                }
                if (password.length() < 6) {
                    inputPassword.setError("At least 6 characters");
                    return;
                }

                btnCreate.setEnabled(false);
                repo.createAccount(name, email, password, role, new ApiCallback<>() {
                    @Override
                    public void onSuccess(Boolean canLoginNow) {
                        Toast.makeText(UsersActivity.this, "Account created for " + name
                                + " (" + ("admin".equals(role) ? "Admin" : "Employee") + ")", Toast.LENGTH_LONG).show();
                        dialog.dismiss();
                        loadUsers();
                        if (canLoginNow != null && !canLoginNow) {
                            new MaterialAlertDialogBuilder(UsersActivity.this)
                                    .setTitle("One more setting")
                                    .setMessage("The account was created, but Supabase still wants the email confirmed "
                                            + "before the first login. In Supabase open Authentication > Sign In / "
                                            + "Providers > Email and turn OFF \"Confirm email\".")
                                    .setPositiveButton("OK", null)
                                    .show();
                        }
                    }

                    @Override
                    public void onError(String message, int status) {
                        btnCreate.setEnabled(true);
                        ApiUi.fail(UsersActivity.this, message, status);
                    }
                });
            });
        });
        dialog.show();
    }
}
