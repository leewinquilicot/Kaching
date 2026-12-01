package com.example.kaching;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Inventory screen: "Low stock" tab and "History" tab.
 * Rows are sample data in the XML. LATER: low stock = products where
 * stock_qty <= reorder_level, history = the inventory_logs table.
 */
public class InventoryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        View lowStockList = findViewById(R.id.lowStockList);
        View historyCard = findViewById(R.id.historyCard);

        // Start on the Low stock tab
        historyCard.setVisibility(View.GONE);

        // EVENT: tabs
        TextView[] tabs = {findViewById(R.id.tab0), findViewById(R.id.tab1)};
        tabs[0].setOnClickListener(v -> {
            UiHelper.selectTab(tabs, 0);
            lowStockList.setVisibility(View.VISIBLE);
            historyCard.setVisibility(View.GONE);
        });
        tabs[1].setOnClickListener(v -> {
            UiHelper.selectTab(tabs, 1);
            lowStockList.setVisibility(View.GONE);
            historyCard.setVisibility(View.VISIBLE);
        });

        // EVENT: filter icon
        findViewById(R.id.btnFilter).setOnClickListener(v ->
                Toast.makeText(this, "Filter by category (coming soon)", Toast.LENGTH_SHORT).show());
    }
}
