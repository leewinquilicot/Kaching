package com.example.kaching;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Stock screen with two tabs:
 *  - Stock-in:   a delivery arrived -> ADD to the stock
 *  - Adjustment: damaged / expired / count correction -> REMOVE from the stock
 *
 * Uses one sample product (Bottled Water). LATER: the scanned barcode
 * picks the product from Supabase, and Save writes to "inventory_logs".
 */
public class StockInActivity extends AppCompatActivity {

    private int currentStock = 8;     // sample value
    private int quantity = 48;        // the number in the big box
    private boolean adjustmentMode = false;
    private String reason = "Damaged";

    private TextView txtQty, txtNewStock, txtCurrentStock, txtQtyLabel;
    private Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stock_in);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        txtQty = findViewById(R.id.txtQty);
        txtNewStock = findViewById(R.id.txtNewStock);
        txtCurrentStock = findViewById(R.id.txtCurrentStock);
        txtQtyLabel = findViewById(R.id.txtQtyLabel);
        btnSave = findViewById(R.id.btnSave);
        LinearLayout reasonRow = findViewById(R.id.reasonRow);
        EditText inputReference = findViewById(R.id.inputReference);
        View referenceBox = (View) inputReference.getParent(); // the label + box together

        // EVENT: the two tabs at the top
        TextView[] tabs = {findViewById(R.id.tab0), findViewById(R.id.tab1)};
        tabs[0].setOnClickListener(v -> {
            UiHelper.selectTab(tabs, 0);
            adjustmentMode = false;
            reasonRow.setVisibility(View.GONE);
            referenceBox.setVisibility(View.VISIBLE);
            updateNumbers();
        });
        tabs[1].setOnClickListener(v -> {
            UiHelper.selectTab(tabs, 1);
            adjustmentMode = true;
            reasonRow.setVisibility(View.VISIBLE);
            referenceBox.setVisibility(View.GONE);
            if (quantity > currentStock) quantity = 1; // can't remove more than we have
            updateNumbers();
        });

        // EVENT: reason chips (only on the Adjustment tab)
        TextView[] reasons = {findViewById(R.id.reason0), findViewById(R.id.reason1), findViewById(R.id.reason2)};
        for (int i = 0; i < reasons.length; i++) {
            final int index = i;
            reasons[i].setOnClickListener(v -> {
                UiHelper.selectChip(reasons, index);
                reason = reasons[index].getText().toString();
            });
        }

        // EVENT: - and + buttons
        findViewById(R.id.btnQtyMinus).setOnClickListener(v -> {
            if (quantity > 1) quantity--;
            updateNumbers();
        });
        findViewById(R.id.btnQtyPlus).setOnClickListener(v -> {
            if (adjustmentMode && quantity >= currentStock) {
                Toast.makeText(this, "Can't remove more than the current stock", Toast.LENGTH_SHORT).show();
                return;
            }
            quantity++;
            updateNumbers();
        });

        // EVENT: Scan delivered item (ZXing later)
        findViewById(R.id.btnScanItem).setOnClickListener(v ->
                Toast.makeText(this, "Barcode scanner (ZXing) will be added here", Toast.LENGTH_SHORT).show());

        // EVENT: Save
        btnSave.setOnClickListener(v -> {
            // TODO Supabase: update products.stock_qty and add a row to inventory_logs
            String message;
            if (adjustmentMode) {
                currentStock = currentStock - quantity;
                message = "Removed " + quantity + " (" + reason + ")";
            } else {
                currentStock = currentStock + quantity;
                message = "Added " + quantity + " to stock";
            }
            Toast.makeText(this, message + " · logged as " + Session.fullName, Toast.LENGTH_LONG).show();
            quantity = 1;
            updateNumbers();
        });

        updateNumbers();
    }

    /** Refreshes the quantity box, current stock, new stock and the button text. */
    private void updateNumbers() {
        int newStock;
        if (adjustmentMode) {
            newStock = currentStock - quantity;
            txtQtyLabel.setText("Quantity to remove");
            btnSave.setText("Save adjustment");
        } else {
            newStock = currentStock + quantity;
            txtQtyLabel.setText("Quantity received");
            btnSave.setText("Save stock-in");
        }
        txtQty.setText(String.valueOf(quantity));
        txtCurrentStock.setText(String.valueOf(currentStock));
        txtNewStock.setText(String.valueOf(newStock));
    }
}
