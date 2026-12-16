package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class AdminHomeActivity extends AppCompatActivity {

    private static final List<String> HOUR_LABELS =
            Arrays.asList("6a", "8a", "10a", "12p", "2p", "4p", "6p", "8p", "10p");

    private KaChingRepository repo;
    private int lowCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_home);
        UiHelper.fitSystemBars(this);
        NavHelper.setup(this);
        repo = KaChingRepository.get(this);

        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        txtSubtitle.setText("Admin · " + Fmt.today().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)));

        findViewById(R.id.btnLowStockAlert).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));

        findViewById(R.id.btnOpenReports).setOnClickListener(v ->
                startActivity(new Intent(this, ReportsActivity.class)));

        findViewById(R.id.tileNewSale).setOnClickListener(v ->
                startActivity(new Intent(this, CheckoutActivity.class)));
        findViewById(R.id.tileAddProduct).setOnClickListener(v ->
                startActivity(new Intent(this, AddProductActivity.class)));

        findViewById(R.id.btnProfile).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));

        // Bell button opens the notifications list
        findViewById(R.id.btnNotifications).setOnClickListener(v ->
                startActivity(new Intent(this, NotificationsActivity.class)));
    }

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

                double[] buckets = new double[9];
                for (Models.HourPoint h : r.hourly) {
                    buckets[Math.min(8, Math.max(0, (h.hour - 6) / 2))] += h.total;
                }
                List<Double> values = new ArrayList<>();
                for (double b : buckets) values.add(b);
                LinearLayout hourCard = ChartHelper.cardOf(findViewById(R.id.hourHeading));
                ChartHelper.clear(hourCard);
                ChartHelper.bars(hourCard, HOUR_LABELS, values, 96);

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