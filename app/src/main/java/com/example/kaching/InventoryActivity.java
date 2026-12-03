package com.example.kaching;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventory screen: "Low stock" tab and "History" tab.
 * History displays dynamic inventory movement logs with filter chips (All, Stock-in, Adjustments).
 */
public class InventoryActivity extends AppCompatActivity {

    private View lowStockList;
    private View historyCard;
    private LinearLayout layoutHistoryList;

    private final List<InventoryLog> allLogs = new ArrayList<>();
    private final List<InventoryLog> displayedLogs = new ArrayList<>();
    private String selectedFilter = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        lowStockList = findViewById(R.id.lowStockList);
        historyCard = findViewById(R.id.historyCard);
        layoutHistoryList = findViewById(R.id.layoutHistoryList);

        // Populate sample mock movement logs
        initSampleLogs();

        // Start on the Low stock tab
        if (historyCard != null) historyCard.setVisibility(View.GONE);
        if (lowStockList != null) lowStockList.setVisibility(View.VISIBLE);

        // EVENT: tabs
        TextView[] tabs = {findViewById(R.id.tab0), findViewById(R.id.tab1)};
        tabs[0].setOnClickListener(v -> switchTab(tabs, 0));
        tabs[1].setOnClickListener(v -> switchTab(tabs, 1));

        // EVENT: "View all" link in history card
        View btnViewAllHistory = findViewById(R.id.btnViewAllHistory);
        if (btnViewAllHistory != null) {
            btnViewAllHistory.setOnClickListener(v -> switchTab(tabs, 1));
        }

        // EVENT: History filter chips
        setupFilterChips();

        // EVENT: filter icon
        findViewById(R.id.btnFilter).setOnClickListener(v ->
                Toast.makeText(this, "Filter by category (coming soon)", Toast.LENGTH_SHORT).show());

        // Render initial logs
        filterAndRenderLogs();
    }

    private void switchTab(TextView[] tabs, int index) {
        UiHelper.selectTab(tabs, index);
        if (index == 0) {
            if (lowStockList != null) lowStockList.setVisibility(View.VISIBLE);
            if (historyCard != null) historyCard.setVisibility(View.GONE);
        } else {
            if (lowStockList != null) lowStockList.setVisibility(View.GONE);
            if (historyCard != null) historyCard.setVisibility(View.VISIBLE);
        }
    }

    private void initSampleLogs() {
        allLogs.clear();
        allLogs.add(new InventoryLog("1", "Bottled Water 500ml", 48, "Stock-in", "Maria S.", "2:05 PM"));
        allLogs.add(new InventoryLog("2", "Siopao Asado", -2, "Damaged", "Paolo R.", "11:40 AM"));
        allLogs.add(new InventoryLog("3", "Strawberry Yogurt", -1, "Expired", "Paolo R.", "9:15 AM"));
        allLogs.add(new InventoryLog("4", "Iced Coffee 350ml", 24, "Stock-in", "Maria S.", "Yesterday · 4:30 PM"));
        allLogs.add(new InventoryLog("5", "Potato Chips 60g", -3, "Count Correction", "Maria S.", "Yesterday · 2:15 PM"));
        allLogs.add(new InventoryLog("6", "AA Batteries 2pc", 12, "Stock-in", "Juan D.", "Nov 29 · 10:00 AM"));
        allLogs.add(new InventoryLog("7", "Toothpaste 50g", -1, "Damaged", "Juan D.", "Nov 28 · 3:20 PM"));
    }

    private void setupFilterChips() {
        TextView chipAll = findViewById(R.id.chipFilterAll);
        TextView chipStockIn = findViewById(R.id.chipFilterStockIn);
        TextView chipAdjustments = findViewById(R.id.chipFilterAdjustments);

        if (chipAll == null || chipStockIn == null || chipAdjustments == null) return;

        TextView[] filterChips = {chipAll, chipStockIn, chipAdjustments};

        chipAll.setOnClickListener(v -> {
            UiHelper.selectChip(filterChips, 0);
            selectedFilter = "All";
            filterAndRenderLogs();
        });

        chipStockIn.setOnClickListener(v -> {
            UiHelper.selectChip(filterChips, 1);
            selectedFilter = "Stock-in";
            filterAndRenderLogs();
        });

        chipAdjustments.setOnClickListener(v -> {
            UiHelper.selectChip(filterChips, 2);
            selectedFilter = "Adjustments";
            filterAndRenderLogs();
        });
    }

    private void filterAndRenderLogs() {
        displayedLogs.clear();
        for (InventoryLog log : allLogs) {
            if ("All".equalsIgnoreCase(selectedFilter)) {
                displayedLogs.add(log);
            } else if ("Stock-in".equalsIgnoreCase(selectedFilter) && log.isStockIn()) {
                displayedLogs.add(log);
            } else if ("Adjustments".equalsIgnoreCase(selectedFilter) && !log.isStockIn()) {
                displayedLogs.add(log);
            }
        }
        renderHistoryList(displayedLogs);
    }

    private void renderHistoryList(List<InventoryLog> logs) {
        if (layoutHistoryList == null) return;
        layoutHistoryList.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(this);
        for (InventoryLog log : logs) {
            View row = inflater.inflate(R.layout.item_inventory_log, layoutHistoryList, false);
            TextView txtQtyBadge = row.findViewById(R.id.txtQtyBadge);
            TextView txtProductName = row.findViewById(R.id.txtProductName);
            TextView txtLogSubtitle = row.findViewById(R.id.txtLogSubtitle);

            int change = log.getQuantityChange();
            if (change > 0) {
                txtQtyBadge.setText("+" + change);
                txtQtyBadge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_tint));
                txtQtyBadge.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
            } else {
                txtQtyBadge.setText(String.valueOf(change));
                if ("Count Correction".equalsIgnoreCase(log.getMovementType())) {
                    txtQtyBadge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.orange_tint));
                    txtQtyBadge.setTextColor(ContextCompat.getColor(this, R.color.orange_text));
                } else {
                    txtQtyBadge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.red_tint));
                    txtQtyBadge.setTextColor(ContextCompat.getColor(this, R.color.red));
                }
            }

            txtProductName.setText(log.getProductName());
            txtLogSubtitle.setText(log.getMovementType() + " · " + log.getStaffName() + " · " + log.getTimestamp());

            layoutHistoryList.addView(row);
        }
    }
}
