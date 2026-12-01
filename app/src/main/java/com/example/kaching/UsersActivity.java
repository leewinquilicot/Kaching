package com.example.kaching;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * User accounts (Admin). Each switch turns an account on or off.
 * New accounts are made in the Supabase dashboard, not in the app.
 * LATER: the switch updates profiles.is_active in Supabase.
 */
public class UsersActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_users);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        // The 5 switches and the names they belong to (same order)
        int[] switchIds = {R.id.switchUser1, R.id.switchUser2, R.id.switchUser3, R.id.switchUser4, R.id.switchUser5};
        String[] names = {"Maria Santos", "Paolo Reyes", "Jenny Lim", "Carlo Dela Cruz", "Ben Torres"};

        for (int i = 0; i < switchIds.length; i++) {
            final String name = names[i];
            MaterialSwitch sw = findViewById(switchIds[i]);

            // EVENT: switch flipped
            sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
                // Fade the whole row when the account is off
                View row = (View) buttonView.getParent();
                row.setAlpha(isChecked ? 1f : 0.6f);

                String status = isChecked ? "activated" : "deactivated";
                Toast.makeText(this, name + " " + status, Toast.LENGTH_SHORT).show();
            });
        }

        // EVENT: filter chips
        TextView[] chips = {findViewById(R.id.chip0), findViewById(R.id.chip1), findViewById(R.id.chip2), findViewById(R.id.chip3)};
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> UiHelper.selectChip(chips, index));
        }
    }
}
