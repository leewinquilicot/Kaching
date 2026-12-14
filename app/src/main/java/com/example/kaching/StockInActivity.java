package com.example.kaching;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Stock screen with two tabs (saved to Supabase through record_stock_movement):
 *  - Stock-in:   a delivery arrived -> ADD to the stock
 *  - Adjustment: damaged / expired / count correction -> REMOVE from the stock (never below zero)
 * Pick the product with "Scan delivered item" / by tapping its name (search by name or barcode),
 * or open this screen from a Low-stock row on the Inventory screen.
 */
public class StockInActivity extends AppCompatActivity {

    private KaChingRepository repo;

    private long productId = -1;      // -1 = no product chosen yet
    private int currentStock = 0;
    private int reorderLevel = 0;
    private int quantity = 1;         // the number in the quantity box
    private boolean adjustmentMode = false;
    private String reason = "Damaged";

    private TextView txtQty, txtNewStock, txtCurrentStock, txtQtyLabel, txtReferenceLabel;
    private TextView txtProductName, txtProductInfo, txtProductLetter, txtReorderLevel, txtLowBadge;
    private EditText inputReference;
    private Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stock_in);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);
        repo = KaChingRepository.get(this);

        // Setup offline warning banner helper state (online by default)
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnSave);

        txtQty = findViewById(R.id.txtQty);
        txtNewStock = findViewById(R.id.txtNewStock);
        txtCurrentStock = findViewById(R.id.txtCurrentStock);
        txtQtyLabel = findViewById(R.id.txtQtyLabel);
        txtReferenceLabel = findViewById(R.id.txtReferenceLabel);
        txtProductName = findViewById(R.id.txtProductName);
        txtProductInfo = findViewById(R.id.txtProductInfo);
        txtProductLetter = findViewById(R.id.txtProductLetter);
        txtReorderLevel = findViewById(R.id.txtReorderLevel);
        txtLowBadge = findViewById(R.id.txtLowBadge);
        inputReference = findViewById(R.id.inputReference);
        btnSave = findViewById(R.id.btnSave);
        LinearLayout reasonRow = findViewById(R.id.reasonRow);

        ((TextView) findViewById(R.id.txtLoggedAs)).setText(
                "Logged as " + Session.fullName + " in inventory history");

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
            if (adjustmentMode && quantity >= currentStock) {
                Toast.makeText(this, "Cannot deduct more than current stock (" + currentStock + ")", Toast.LENGTH_SHORT).show();
                return;
            }
            quantity++;
            updateNumbers();
        });

        // EVENT: choose the product (scan button or tap the product name)
        findViewById(R.id.btnScanItem).setOnClickListener(v -> showProductPicker());
        txtProductName.setOnClickListener(v -> showProductPicker());

        // EVENT: Save -> database
        btnSave.setOnClickListener(v -> save());

        // Opened from a Low-stock row? Then the product is already chosen.
        long id = getIntent().getLongExtra("productId", -1);
        if (id >= 0) {
            bindProduct(id, getIntent().getStringExtra("name"), getIntent().getStringExtra("barcode"),
                    getIntent().getStringExtra("category"),
                    getIntent().getIntExtra("stock", 0), getIntent().getIntExtra("reorder", 0));
        } else {
            txtProductName.setText("Tap to choose a product");
            txtProductInfo.setText("Search by name or barcode");
            txtProductLetter.setText("?");
            txtLowBadge.setVisibility(View.GONE);
        }
        updateNumbers();
    }

    // ============================================================ PRODUCT PICKER

    private void bindProduct(long id, String name, String barcode, String category, int stock, int reorder) {
        productId = id;
        currentStock = stock;
        reorderLevel = reorder;
        quantity = 1;
        txtProductName.setText(name);
        txtProductInfo.setText(barcode + (category == null ? "" : " · " + category));
        txtProductLetter.setText(name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT));
        txtReorderLevel.setText(String.valueOf(reorder));
        txtLowBadge.setVisibility(stock <= reorder ? View.VISIBLE : View.GONE);
        updateNumbers();
    }

    private void showProductPicker() {
        repo.listProducts(null, null, new ApiCallback<List<Models.Product>>() {
            @Override
            public void onSuccess(List<Models.Product> all) {
                if (isFinishing()) return;
                openPickerDialog(all == null ? new ArrayList<Models.Product>() : all);
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(StockInActivity.this, message, status);
            }
        });
    }

    private void openPickerDialog(final List<Models.Product> all) {
        float d = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, Math.round(8 * d), pad, 0);

        final EditText search = new EditText(this);
        search.setHint("Search name or barcode");
        search.setSingleLine(true);
        box.addView(search);

        ListView listView = new ListView(this);
        listView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(320 * d)));
        box.addView(listView);

        final List<Models.Product> shown = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, new ArrayList<String>());
        listView.setAdapter(adapter);

        final Runnable refill = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            shown.clear();
            adapter.clear();
            for (Models.Product p : all) {
                if (q.isEmpty() || p.name.toLowerCase(Locale.ROOT).contains(q) || p.barcode.contains(q)) {
                    shown.add(p);
                    adapter.add(p.name + "  ·  " + p.stockQty + " in stock");
                }
            }
            adapter.notifyDataSetChanged();
        };
        refill.run();
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refill.run();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Choose product")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .create();
        listView.setOnItemClickListener((parent, view, position, id) -> {
            Models.Product p = shown.get(position);
            bindProduct(p.id, p.name, p.barcode, p.categoryName(), p.stockQty, p.reorderLevel);
            dialog.dismiss();
        });
        dialog.show();
    }

    // ==================================================================== SAVE

    private void save() {
        if (productId < 0) {
            Toast.makeText(this, "Choose a product first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (adjustmentMode && currentStock <= 0) {
            Toast.makeText(this, "This product has no stock to deduct.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String referenceText = inputReference.getText().toString().trim();
        final int qty = quantity;
        final boolean adjusting = adjustmentMode;
        final String reasonUsed = reason;
        btnSave.setEnabled(false);

        ApiCallback<Integer> cb = new ApiCallback<Integer>() {
            @Override
            public void onSuccess(Integer newStock) {
                btnSave.setEnabled(true);
                if (newStock != null) currentStock = newStock;
                String message = adjusting ? "Deducted " + qty + " (" + reasonUsed + ")" : "Added " + qty + " to stock";
                Toast.makeText(StockInActivity.this, message + " · logged as " + Session.fullName,
                        Toast.LENGTH_LONG).show();
                quantity = 1;
                inputReference.setText("");
                txtLowBadge.setVisibility(currentStock <= reorderLevel ? View.VISIBLE : View.GONE);
                updateNumbers();
            }

            @Override
            public void onError(String message, int status) {
                btnSave.setEnabled(true);
                ApiUi.fail(StockInActivity.this, message, status);
            }
        };

        if (adjusting) {
            // The chip says "Count correction"; the database value is "Count Correction"
            String dbReason = reasonUsed.equalsIgnoreCase("Count correction") ? "Count Correction" : reasonUsed;
            int signed = "Count Correction".equals(dbReason) ? -qty : qty; // this screen only deducts
            repo.adjustStock(productId, signed, dbReason, referenceText, cb);
        } else {
            repo.stockIn(productId, qty, referenceText, cb);
        }
    }

    /** Refreshes the quantity box, current stock, new stock and the button text. */
    private void updateNumbers() {
        int newStock;
        if (adjustmentMode) {
            if (quantity > currentStock) quantity = Math.max(1, currentStock);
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
