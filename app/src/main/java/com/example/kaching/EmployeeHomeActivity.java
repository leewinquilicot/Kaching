package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Employee home (dashboard): New sale button, shortcut tiles, running-low list. */
public class EmployeeHomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_employee_home);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this); // bottom menu

        // Greeting uses the first name of whoever logged in
        TextView txtTitle = findViewById(R.id.txtTitle);
        String firstName = Session.fullName.split(" ")[0];
        txtTitle.setText("Hi, " + firstName + "!");

        // EVENT: big orange New sale button
        findViewById(R.id.btnNewSale).setOnClickListener(v ->
                startActivity(new Intent(this, CheckoutActivity.class)));

        // EVENT: the 4 shortcut tiles
        findViewById(R.id.tileStockIn).setOnClickListener(v ->
                startActivity(new Intent(this, StockInActivity.class)));
        findViewById(R.id.tileLowStock).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));
        findViewById(R.id.tileMySales).setOnClickListener(v ->
                startActivity(new Intent(this, SalesHistoryActivity.class)));
        findViewById(R.id.tilePriceCheck).setOnClickListener(v ->
                startActivity(new Intent(this, CheckoutActivity.class)));

        // EVENT: "See all" on the Running low card
        findViewById(R.id.btnSeeAllLow).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));

        // EVENT: bell icon
        findViewById(R.id.btnNotifications).setOnClickListener(v ->
                Toast.makeText(this, "3 new low-stock alerts", Toast.LENGTH_SHORT).show());
    }
}
