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
        initSampleUsers();

        // Filter chips setup
        setupFilterChips();

        // Render initial user list
        filterAndRenderUsers();
    }

    private void initSampleUsers() {
        allUsers.clear();
        allUsers.add(new UserAccount("1", "Maria Santos", "maria@kaching.store", "MS", "Employee", true));
        allUsers.add(new UserAccount("2", "Paolo Reyes", "paolo@kaching.store", "PR", "Employee", true));
        allUsers.add(new UserAccount("3", "Jenny Lim", "jenny@kaching.store", "JL", "Employee", true));
        allUsers.add(new UserAccount("4", "Carlo Dela Cruz", "carlo@kaching.store", "CD", "Admin", true));
        allUsers.add(new UserAccount("5", "Ben Torres", "ben@kaching.store", "BT", "Employee", false));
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
            switchStatus.setOnCheckedChangeListener((buttonView, isChecked) -> {
                user.setActive(isChecked);
                row.setAlpha(isChecked ? 1f : 0.6f);
                String statusMsg = isChecked ? "activated" : "deactivated";
                Toast.makeText(this, user.getName() + " " + statusMsg, Toast.LENGTH_SHORT).show();
                filterAndRenderUsers();
            });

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
                boolean activeState = switchSheetStatus != null && switchSheetStatus.isChecked();
                user.setRole(selectedRole[0]);
                user.setActive(activeState);

                Toast.makeText(this, "Updated " + user.getName() + " (" + user.getRole() + ", " + (user.isActive() ? "Active" : "Deactivated") + ")", Toast.LENGTH_SHORT).show();

                filterAndRenderUsers();
                dialog.dismiss();
            });
        }

        dialog.show();
    }
}
