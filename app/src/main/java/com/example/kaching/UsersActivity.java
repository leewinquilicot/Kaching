package com.example.kaching;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.List;

/**
 * User accounts (Admin). Allows Admin to manage user roles (Admin vs Employee)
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

        // Populate mock users list
        repo = KaChingRepository.get(this);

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
        repo.listUsers(new ApiCallback<List<Models.Profile>>() {
            @Override
            public void onSuccess(List<Models.Profile> list) {
                if (isFinishing()) return;
                allUsers.clear();
                if (list != null) {
                    for (Models.Profile p : list) {
                        String name = (p.fullName == null || p.fullName.trim().isEmpty()) ? p.email : p.fullName;
                        allUsers.add(new UserAccount(p.id, name, p.email == null ? "" : p.email,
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
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                UiHelper.selectChip(chips, index);
                currentFilter = chips[index].getText().toString();
                filterAndRenderUsers();
            });
        }
    }

    private void filterAndRenderUsers() {
        displayedUsers.clear();
        int totalCount = allUsers.size();
        int deactivatedCount = 0;

        for (UserAccount user : allUsers) {
            if (!user.isActive()) deactivatedCount++;

            if ("All".equalsIgnoreCase(currentFilter)) {
                displayedUsers.add(user);
            } else if ("Admins".equalsIgnoreCase(currentFilter) && "Admin".equalsIgnoreCase(user.getRole())) {
                displayedUsers.add(user);
            } else if ("Employees".equalsIgnoreCase(currentFilter) && "Employee".equalsIgnoreCase(user.getRole())) {
                displayedUsers.add(user);
            } else if ("Deactivated".equalsIgnoreCase(currentFilter) && !user.isActive()) {
                displayedUsers.add(user);
            }
        }

        if (txtSubtitle != null) {
            txtSubtitle.setText(totalCount + " accounts · " + deactivatedCount + " deactivated");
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

            switchStatus.setOnCheckedChangeListener(null);
            switchStatus.setChecked(user.isActive());
            switchStatus.setOnCheckedChangeListener((buttonView, isChecked) ->
                    repo.setUserActive(user.getId(), isChecked, new ApiCallback<Models.Profile>() {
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

            // Tapping row opens bottom sheet to manage role and status
            row.setOnClickListener(v -> showManageUserBottomSheet(user));

            layoutUsersList.addView(row);
        }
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
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_manage_user, null);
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

        chipEmployee.setOnClickListener(v -> {
            UiHelper.selectTab(roleChips, 0);
            selectedRole[0] = "Employee";
        });

        chipAdmin.setOnClickListener(v -> {
            UiHelper.selectTab(roleChips, 1);
            selectedRole[0] = "Admin";
        });

        if (switchSheetStatus != null) {
            switchSheetStatus.setChecked(user.isActive());
            switchSheetStatus.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (txtStatusHint != null) {
                    txtStatusHint.setText(isChecked ? "Active account can log in" : "Deactivated account cannot log in");
                }
            });
        }

        if (btnSaveUser != null) {
            btnSaveUser.setOnClickListener(v -> {
                final boolean activeState = switchSheetStatus != null && switchSheetStatus.isChecked();
                final String newRole = "Admin".equalsIgnoreCase(selectedRole[0]) ? "admin" : "employee";
                btnSaveUser.setEnabled(false);
                repo.setUserRole(user.getId(), newRole, new ApiCallback<Models.Profile>() {
                    @Override
                    public void onSuccess(Models.Profile p1) {
                        repo.setUserActive(user.getId(), activeState, new ApiCallback<Models.Profile>() {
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
}
