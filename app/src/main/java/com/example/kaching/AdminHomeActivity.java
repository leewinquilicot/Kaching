package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** this is AdminHomeActivity.java, Admin home (store overview): sales today, low-stock warning, sales by hour, best sellers. All from Supabase. */
public class AdminHomeActivity extends AppCompatActivity {

    // The 9 bars of "Sales by hour": each covers 2 hours starting at 6 AM
    private static final List<String> HOUR_LABELS =
            Arrays.asList("6a", "8a", "10a", "12p", "2p", "4p", "6p", "8p", "10p");

    private KaChingRepository repo;
    private int lowCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_home);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this); // bottom menu
        repo = KaChingRepository.get(this);

        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        txtSubtitle.setText("Admin · " + Fmt.today().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)));

        // EVENT: red "N items are at or below reorder level" bar
        findViewById(R.id.btnLowStockAlert).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));

        // EVENT: "Reports" link on the Best sellers card
        findViewById(R.id.btnOpenReports).setOnClickListener(v ->
                startActivity(new Intent(this, ReportsActivity.class)));

        // EVENT: the two tiles at the bottom
        findViewById(R.id.tileNewSale).setOnClickListener(v ->
                startActivity(new Intent(this, CheckoutActivity.class)));
        findViewById(R.id.tileAddProduct).setOnClickListener(v ->
                startActivity(new Intent(this, AddProductActivity.class)));

        // EVENT: icons in the green bar
        findViewById(R.id.btnProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.btnNotifications).setOnClickListener(v ->
                Toast.makeText(this, lowCount == 0 ? "No low-stock items"
                                : lowCount + (lowCount == 1 ? " item is" : " items are") + " low on stock",
                        Toast.LENGTH_SHORT).show());
    }

    /** Reload every time we come back (e.g. after adding a product or restocking). */
    @Override
    protected void onResume() {
        super.onResume();
        loadReport();
        loadLowStock();
    }

    private void loadReport() {
        repo.adminReport("day", new ApiCallback<Models.AdminReport>() {
            @Override
            public void onSuccess(Models.AdminReport r) {
                if (isFinishing()) return;
                ((TextView) findViewById(R.id.txtSalesToday)).setText(Fmt.peso(r.totalSales));
                ((TextView) findViewById(R.id.txtTxnCount)).setText(String.valueOf(r.txnCount));
                ((TextView) findViewById(R.id.txtAvg)).setText("Avg " + Fmt.peso(r.avgSale) + " each");
                ChartHelper.changeText((TextView) findViewById(R.id.txtChange), r.changePct, "yesterday");

                // Sales by hour -> 9 buckets of 2 hours
                double[] buckets = new double[9];
                for (Models.HourPoint h : r.hourly) {
                    buckets[Math.min(8, Math.max(0, (h.hour - 6) / 2))] += h.total;
                }
                List<Double> values = new ArrayList<>();
                for (double b : buckets) values.add(b);
                LinearLayout hourCard = ChartHelper.cardOf(findViewById(R.id.hourHeading));
                ChartHelper.clear(hourCard);
                ChartHelper.bars(hourCard, HOUR_LABELS, values, 96);

                // Best sellers (top 3)
                LinearLayout bestCard = ChartHelper.cardOf(findViewById(R.id.bestHeading));
                ChartHelper.clear(bestCard);
                if (r.bestSellers == null || r.bestSellers.isEmpty()) {
                    ChartHelper.empty(bestCard, "No sales yet today.");
                } else {
                    ChartHelper.bestSellers(bestCard, r.bestSellers, 3);
                }
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(AdminHomeActivity.this, message, status);
            }
        });
    }

    private void loadLowStock() {
        repo.listLowStock(new ApiCallback<List<Models.LowStockItem>>() {
            @Override
            public void onSuccess(List<Models.LowStockItem> list) {
                if (isFinishing()) return;
                lowCount = list == null ? 0 : list.size();
                View bar = findViewById(R.id.btnLowStockAlert);
                bar.setVisibility(lowCount == 0 ? View.GONE : View.VISIBLE);
                ((TextView) findViewById(R.id.txtLowStock)).setText(
                        lowCount + (lowCount == 1 ? " item is" : " items are") + " at or below reorder level");
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(AdminHomeActivity.this, message, status);
            }
        });
    }
}
