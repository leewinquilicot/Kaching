package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Sales reports (Admin). Day / Week / Month tabs swap the sample numbers.
 * Provides a button to view all transactions in Admin mode.
 */
public class ReportsActivity extends AppCompatActivity {

    // Sample numbers for Day, Week, Month (same order as the tabs)
    private final String[] periods = {"Tuesday, Dec 1, 2026", "Nov 23 – Nov 29, 2026", "November 2026"};
    private final String[] totals = {"₱48,215.75", "₱312,480.25", "₱1,326,904.50"};
    private final String[] counts = {"312", "2,046", "8,731"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        TextView txtTotalSales = findViewById(R.id.txtTotalSales);
        TextView txtTxnCount = findViewById(R.id.txtTxnCount);

        // EVENT: Day / Week / Month tabs
        TextView[] tabs = {findViewById(R.id.tab0), findViewById(R.id.tab1), findViewById(R.id.tab2)};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            tabs[i].setOnClickListener(v -> {
                UiHelper.selectTab(tabs, index);
                txtSubtitle.setText(periods[index]);
                txtTotalSales.setText(totals[index]);
                txtTxnCount.setText(counts[index]);
            });
        }

        // EVENT: View All Transactions button -> opens SalesHistoryActivity in Admin mode
        findViewById(R.id.btnViewAllTransactions).setOnClickListener(v -> {
            Session.isAdmin = true;
            Intent intent = new Intent(this, SalesHistoryActivity.class);
            startActivity(intent);
        });

        // EVENT: share icon
        findViewById(R.id.btnExport).setOnClickListener(v ->
                Toast.makeText(this, "Export as PDF (additional feature)", Toast.LENGTH_SHORT).show());
    }
}
