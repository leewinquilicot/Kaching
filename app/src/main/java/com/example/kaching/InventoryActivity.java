package com.example.kaching;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import android.content.Intent;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventory screen: "Low stock" tab and "History" tab.
 * History displays dynamic inventory movement logs with filter chips (All, Stock-in, Adjustments).
 */
public class InventoryActivity extends AppCompatActivity {

    private KaChingRepository repo;
    private List<Models.LowStockItem> lowStockAll = new ArrayList<>();
    private String lowStockCategory = null;   // null = all categories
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

        repo = KaChingRepository.get(this);
        lowStockList = findViewById(R.id.lowStockList);
        historyCard = findViewById(R.id.historyCard);
        layoutHistoryList = findViewById(R.id.layoutHistoryList);

        // Data is loaded from Supabase in onResume()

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
        findViewById(R.id.btnFilter).setOnClickListener(v -> showCategoryFilter());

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

    /** Reload every time we come back (e.g. after saving a stock-in). */
    @Override
    protected void onResume() {
        super.onResume();
        loadLowStock();
        loadLogs();
    }

    /** History tab: the real movement log from the database. */
    private void loadLogs() {
        repo.listInventoryLogs(100, new ApiCallback<List<Models.InventoryLog>>() {
            @Override
            public void onSuccess(List<Models.InventoryLog> list) {
                if (isFinishing()) return;
                allLogs.clear();
                if (list != null) {
                    for (Models.InventoryLog l : list) {
                        allLogs.add(new InventoryLog(
                                String.valueOf(l.id),
                                l.productName == null ? "(deleted product)" : l.productName,
                                l.changeQty,
                                l.reason,
                                l.userName == null ? "Unknown" : l.userName,
                                l.createdAt == null ? "" : Fmt.dateTime(l.createdAt)));
                    }
                }
                filterAndRenderLogs();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(InventoryActivity.this, message, status);
            }
        });
    }

    /** Low stock tab: products at or below their reorder level (low_stock_products view). */
    private void loadLowStock() {
        repo.listLowStock(new ApiCallback<List<Models.LowStockItem>>() {
            @Override
            public void onSuccess(List<Models.LowStockItem> list) {
                if (isFinishing()) return;
                lowStockAll = list == null ? new ArrayList<Models.LowStockItem>() : list;
                applyLowStockFilter();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(InventoryActivity.this, message, status);
            }
        });
    }

    private void renderLowStock(List<Models.LowStockItem> list) {
        if (!(lowStockList instanceof LinearLayout)) return;
        LinearLayout box = (LinearLayout) lowStockList;
        box.removeAllViews();

        int n = list.size();
        TextView sub = findViewById(R.id.txtSubtitle);
        if (sub != null) {
            sub.setText(n + (n == 1 ? " item is" : " items are") + " at or below reorder level");
        }
        if (n == 0) {
            TextView tv = new TextView(this);
            tv.setText("All items are above their reorder level.");
            tv.setTextColor(ContextCompat.getColor(this, R.color.muted));
            tv.setPadding(0, 40, 0, 40);
            box.addView(tv);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (Models.LowStockItem it : list) {
            View row = inflater.inflate(R.layout.item_low_stock, box, false);
            ((TextView) row.findViewById(R.id.txtLetter)).setText(it.letter());
            ((TextView) row.findViewById(R.id.txtName)).setText(it.name);
            ((TextView) row.findViewById(R.id.txtLeft)).setText(it.stockQty + " left");
            ((TextView) row.findViewById(R.id.txtReorder)).setText("Reorder at " + it.reorderLevel);
            int pct = it.reorderLevel <= 0 ? 0 : Math.min(100, it.stockQty * 100 / it.reorderLevel);
            ((android.widget.ProgressBar) row.findViewById(R.id.barLevel)).setProgress(pct);

            // Tap a row -> restock that product
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, StockInActivity.class);
                intent.putExtra("productId", it.id);
                intent.putExtra("name", it.name);
                intent.putExtra("barcode", it.barcode);
                intent.putExtra("category", it.categoryName);
                intent.putExtra("stock", it.stockQty);
                intent.putExtra("reorder", it.reorderLevel);
                startActivity(intent);
            });
            box.addView(row);
        }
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

    /** Shows only the low-stock items of the chosen category (or all of them). */
    private void applyLowStockFilter() {
        List<Models.LowStockItem> shown = new ArrayList<>();
        for (Models.LowStockItem it : lowStockAll) {
            if (lowStockCategory == null || lowStockCategory.equalsIgnoreCase(it.categoryName)) shown.add(it);
        }
        renderLowStock(shown);
    }

    /** Filter icon: pick a category from the database. */
    private void showCategoryFilter() {
        repo.listCategories(new ApiCallback<List<Models.Category>>() {
            @Override
            public void onSuccess(List<Models.Category> list) {
                if (isFinishing()) return;
                final List<String> names = new ArrayList<>();
                names.add("All categories");
                if (list != null) for (Models.Category c : list) names.add(c.name);
                new androidx.appcompat.app.AlertDialog.Builder(InventoryActivity.this)
                        .setTitle("Show low stock for")
                        .setItems(names.toArray(new String[0]), (dialog, which) -> {
                            lowStockCategory = which == 0 ? null : names.get(which);
                            applyLowStockFilter();
                            Toast.makeText(InventoryActivity.this, "Showing: " + names.get(which),
                                    Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(InventoryActivity.this, message, status);
            }
        });
    }
}
