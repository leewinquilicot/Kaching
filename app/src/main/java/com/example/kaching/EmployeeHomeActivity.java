package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Employee home (dashboard): New sale button, shortcut tiles, price check, running-low list.
 */
public class EmployeeHomeActivity extends AppCompatActivity {

    private static class PriceCheckProduct {
        String name;
        String barcode;
        String category;
        double price;
        int stock;
        int reorderLevel;

        PriceCheckProduct(String name, String barcode, String category, double price, int stock, int reorderLevel) {
            this.name = name;
            this.barcode = barcode;
            this.category = category;
            this.price = price;
            this.stock = stock;
            this.reorderLevel = reorderLevel;
        }
    }

    private final List<PriceCheckProduct> sampleProducts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_employee_home);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this); // bottom menu

        // Initialize sample dataset
        initSampleProducts();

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

        // EVENT: Price check card opens price check lookup bottom sheet
        findViewById(R.id.tilePriceCheck).setOnClickListener(v -> showPriceCheckBottomSheet());

        // EVENT: "See all" on the Running low card
        findViewById(R.id.btnSeeAllLow).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));

        // EVENT: bell icon
        findViewById(R.id.btnNotifications).setOnClickListener(v ->
                Toast.makeText(this, "3 new low-stock alerts", Toast.LENGTH_SHORT).show());
    }

    private void initSampleProducts() {
        sampleProducts.clear();
        sampleProducts.add(new PriceCheckProduct("Iced Coffee 350ml", "4801234500456", "Drinks", 65.00, 42, 12));
        sampleProducts.add(new PriceCheckProduct("Bottled Water 500ml", "4801234500789", "Drinks", 25.00, 8, 24));
        sampleProducts.add(new PriceCheckProduct("Siopao Asado", "4801234500123", "Hot Foods", 45.00, 4, 10));
        sampleProducts.add(new PriceCheckProduct("Hotdog Sandwich", "4801234501014", "Hot Foods", 59.00, 18, 10));
        sampleProducts.add(new PriceCheckProduct("Potato Chips 60g", "4801234502011", "Snacks", 38.00, 55, 20));
        sampleProducts.add(new PriceCheckProduct("Ice Cream Cup", "4801234503018", "Frozen", 35.00, 26, 15));
        sampleProducts.add(new PriceCheckProduct("Toothpaste 50g", "4801234504015", "Personal Care", 49.00, 31, 10));
        sampleProducts.add(new PriceCheckProduct("Chocolate Milk 250ml", "4801234500999", "Drinks", 32.00, 3, 12));
        sampleProducts.add(new PriceCheckProduct("San Miguel Pale Pilsen 330ml", "4801234500555", "Drinks", 60.00, 15, 10));
        sampleProducts.add(new PriceCheckProduct("Century Tuna Flakes 180g", "4801234500333", "Household", 55.00, 22, 10));
    }

    /**
     * Opens Price Check Material Bottom Sheet for looking up product price and stock.
     */
    private void showPriceCheckBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_price_check, null);
        dialog.setContentView(sheetView);

        ImageButton btnCloseSheet = sheetView.findViewById(R.id.btnCloseSheet);
        EditText inputPriceSearch = sheetView.findViewById(R.id.inputPriceSearch);
        ImageButton btnScanPriceCheck = sheetView.findViewById(R.id.btnScanPriceCheck);
        TextView txtResultCount = sheetView.findViewById(R.id.txtResultCount);
        LinearLayout layoutResults = sheetView.findViewById(R.id.layoutPriceCheckResults);

        if (btnCloseSheet != null) btnCloseSheet.setOnClickListener(v -> dialog.dismiss());

        // Render function
        Consumer<List<PriceCheckProduct>> renderResults = results -> {
            if (layoutResults == null) return;
            layoutResults.removeAllViews();

            if (txtResultCount != null) {
                txtResultCount.setText("Showing " + results.size() + (results.size() == 1 ? " product" : " products"));
            }

            LayoutInflater inflater = getLayoutInflater();
            for (PriceCheckProduct p : results) {
                View row = inflater.inflate(R.layout.item_price_check_result, layoutResults, false);
                TextView txtInitial = row.findViewById(R.id.txtInitial);
                TextView txtName = row.findViewById(R.id.txtProductName);
                TextView txtMeta = row.findViewById(R.id.txtProductMeta);
                TextView txtPrice = row.findViewById(R.id.txtProductPrice);
                TextView txtStock = row.findViewById(R.id.txtProductStock);

                String initial = p.name.isEmpty() ? "P" : p.name.substring(0, 1).toUpperCase();
                txtInitial.setText(initial);
                styleInitialBadge(txtInitial, p.category);

                txtName.setText(p.name);
                txtMeta.setText(p.category + " · " + p.barcode);
                txtPrice.setText(Session.peso(p.price));
                txtStock.setText(p.stock + " in stock");

                if (p.stock <= p.reorderLevel) {
                    txtStock.setTextColor(ContextCompat.getColor(this, R.color.red));
                } else {
                    txtStock.setTextColor(ContextCompat.getColor(this, R.color.muted));
                }

                layoutResults.addView(row);
            }
        };

        // Render initial list
        renderResults.accept(sampleProducts);

        // Search listener
        if (inputPriceSearch != null) {
            inputPriceSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String query = s.toString().toLowerCase().trim();
                    List<PriceCheckProduct> filtered = new ArrayList<>();
                    for (PriceCheckProduct p : sampleProducts) {
                        if (p.name.toLowerCase().contains(query) || p.barcode.toLowerCase().contains(query) || p.category.toLowerCase().contains(query)) {
                            filtered.add(p);
                        }
                    }
                    renderResults.accept(filtered);
                }

                @Override
                public void afterTextChanged(Editable s) { }
            });
        }

        // Scan barcode button listener
        if (btnScanPriceCheck != null) {
            btnScanPriceCheck.setOnClickListener(v ->
                    Toast.makeText(this, "Barcode scanner (ZXing) will scan and auto-fill barcode", Toast.LENGTH_SHORT).show());
        }

        dialog.show();
    }

    private void styleInitialBadge(TextView badge, String category) {
        if ("Drinks".equalsIgnoreCase(category)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.blue_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.blue_text));
        } else if ("Hot Foods".equalsIgnoreCase(category)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.orange_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.orange_text));
        } else if ("Snacks".equalsIgnoreCase(category)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.yellow_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.yellow_text));
        } else if ("Frozen".equalsIgnoreCase(category)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.purple_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.purple_text));
        } else {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
        }
    }
}
