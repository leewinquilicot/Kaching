package com.example.kaching;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Sales history. Employees see only their own transactions.
 * The rows are sample data written in the XML for now.
 * LATER: load the rows from the Supabase "transactions" table.
 */
public class SalesHistoryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sales_history);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        // Admins see everyone's sales, employees only their own
        TextView txtTitle = findViewById(R.id.txtTitle);
        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        if (Session.isAdmin) {
            txtTitle.setText("All transactions");
            txtSubtitle.setText("Showing sales of all crew");
        }

        // EVENT: date chips (Today / Yesterday / This week / Pick date)
        TextView[] chips = {
                findViewById(R.id.chip0), findViewById(R.id.chip1),
                findViewById(R.id.chip2), findViewById(R.id.chip3)
        };
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                UiHelper.selectChip(chips, index);
                Toast.makeText(this, "Showing: " + chips[index].getText(), Toast.LENGTH_SHORT).show();
            });
        }
    }
}
