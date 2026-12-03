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
 *  - Adjustment: damaged / expired / count correction -> REMOVE from the stock (preventing negative totals)
 */
public class StockInActivity extends AppCompatActivity {

    private int currentStock = 8;     // sample value
    private int quantity = 48;        // the number in the quantity box
    private boolean adjustmentMode = false;
    private String reason = "Damaged";

    private TextView txtQty, txtNewStock, txtCurrentStock, txtQtyLabel, txtReferenceLabel;
    private EditText inputReference;
    private Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stock_in);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        // Setup offline warning banner helper state (online by default)
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnSave);

        txtQty = findViewById(R.id.txtQty);
        txtNewStock = findViewById(R.id.txtNewStock);
        txtCurrentStock = findViewById(R.id.txtCurrentStock);
        txtQtyLabel = findViewById(R.id.txtQtyLabel);
        txtReferenceLabel = findViewById(R.id.txtReferenceLabel);
        inputReference = findViewById(R.id.inputReference);
        btnSave = findViewById(R.id.btnSave);
        LinearLayout reasonRow = findViewById(R.id.reasonRow);

        // EVENT: the two tabs at the top
        TextView[] tabs = {findViewById(R.id.tab0), findViewById(R.id.tab1)};
        tabs[0].setOnClickListener(v -> {
            UiHelper.selectTab(tabs, 0);
            adjustmentMode = false;
            reasonRow.setVisibility(View.GONE);
            updateNumbers();
        });
        tabs[1].setOnClickListener(v -> {
            UiHelper.selectTab(tabs, 1);
            adjustmentMode = true;
            reasonRow.setVisibility(View.VISIBLE);
            if (quantity > currentStock) {
                quantity = Math.max(1, currentStock);
            }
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
            if (quantity > 1) {
                quantity--;
                updateNumbers();
            }
        });
        findViewById(R.id.btnQtyPlus).setOnClickListener(v -> {
            if (adjustmentMode) {
                if (quantity >= currentStock) {
                    Toast.makeText(this, "Cannot deduct more than current stock (" + currentStock + ")", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            quantity++;
            updateNumbers();
        });

        // EVENT: Scan delivered item
        findViewById(R.id.btnScanItem).setOnClickListener(v ->
                Toast.makeText(this, "Barcode scanner (ZXing) will be added here", Toast.LENGTH_SHORT).show());

        // EVENT: Save
        btnSave.setOnClickListener(v -> {
            String referenceText = inputReference.getText().toString().trim();
            String message;
            if (adjustmentMode) {
                currentStock = currentStock - quantity;
                message = "Deducted " + quantity + " (" + reason + ")";
            } else {
                currentStock = currentStock + quantity;
                message = "Added " + quantity + " to stock";
            }
            if (!referenceText.isEmpty()) {
                message += " [Ref: " + referenceText + "]";
            }
            Toast.makeText(this, message + " · logged as " + Session.fullName, Toast.LENGTH_LONG).show();
            quantity = 1;
            if (inputReference != null) inputReference.setText("");
            updateNumbers();
        });

        updateNumbers();
    }

    /** Refreshes the quantity box, current stock, new stock and the button text. */
    private void updateNumbers() {
        int newStock;
        if (adjustmentMode) {
            if (quantity > currentStock) {
                quantity = Math.max(1, currentStock);
            }
            newStock = Math.max(0, currentStock - quantity);
            txtQtyLabel.setText("Quantity to deduct");
            if (txtReferenceLabel != null) txtReferenceLabel.setText("Notes / Reason details (optional)");
            if (inputReference != null) inputReference.setHint("e.g. Damaged in transit, expired batch");
            btnSave.setText("Save Adjustment");
        } else {
            newStock = currentStock + quantity;
            txtQtyLabel.setText("Quantity received");
            if (txtReferenceLabel != null) txtReferenceLabel.setText("Delivery reference (optional)");
            if (inputReference != null) inputReference.setHint("e.g. DR-10294");
            btnSave.setText("Save stock-in");
        }
        txtQty.setText(String.valueOf(quantity));
        txtCurrentStock.setText(String.valueOf(currentStock));
        txtNewStock.setText(String.valueOf(newStock));
    }
}
