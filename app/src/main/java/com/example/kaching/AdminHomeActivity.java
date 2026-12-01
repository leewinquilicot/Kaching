package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Admin home (store overview): sales today, low-stock warning, chart, best sellers. */
public class AdminHomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_home);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this); // bottom menu

        // EVENT: red "6 items are at or below reorder level" bar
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
                Toast.makeText(this, "6 items are low on stock", Toast.LENGTH_SHORT).show());
    }
}
