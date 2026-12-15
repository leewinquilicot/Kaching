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

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class EmployeeHomeActivity extends AppCompatActivity {

    private static class PriceCheckProduct {
        String name;
        String barcode;
        String category;
        double price;
        int stock;
        int reorderLevel;
        String imageUrl;

        PriceCheckProduct(String name, String barcode, String category,
                          double price, int stock, int reorderLevel, String imageUrl) {
            this.name = name;
            this.barcode = barcode;
            this.category = category;
            this.price = price;
            this.stock = stock;
            this.reorderLevel = reorderLevel;
            this.imageUrl = imageUrl;
        }
    }

    private KaChingRepository repo;
    private int lowCount = 0;

    private ActivityResultLauncher<ScanOptions> priceCheckScanner;
    private EditText priceCheckInputField;
    private Runnable priceCheckApplyFilter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_employee_home);
        UiHelper.fitSystemBars(this);
        NavHelper.setup(this);
        repo = KaChingRepository.get(this);

        TextView txtTitle = findViewById(R.id.txtTitle);
        String fullName = Session.fullName == null ? "" : Session.fullName.trim();
        String firstName = fullName.isEmpty() ? "there" : fullName.split(" ")[0];
        txtTitle.setText("Hi, " + firstName + "!");

        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        txtSubtitle.setText("Employee · " + Fmt.today().format(
                DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)));

        priceCheckScanner = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null && priceCheckInputField != null) {
                priceCheckInputField.setText(result.getContents().trim());
                if (priceCheckApplyFilter != null) priceCheckApplyFilter.run();
            }
        });

        findViewById(R.id.btnNewSale).setOnClickListener(v ->
                startActivity(new Intent(this, CheckoutActivity.class)));

        findViewById(R.id.tileStockIn).setOnClickListener(v ->
                startActivity(new Intent(this, StockInActivity.class)));
        findViewById(R.id.tileLowStock).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));
        findViewById(R.id.tileMySales).setOnClickListener(v ->
                startActivity(new Intent(this, SalesHistoryActivity.class)));

        findViewById(R.id.tilePriceCheck).setOnClickListener(v ->
                showPriceCheckBottomSheet());

        findViewById(R.id.btnSeeAllLow).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryActivity.class)));

        findViewById(R.id.btnNotifications).setOnClickListener(v ->
                Toast.makeText(this, lowCount == 0 ? "No low-stock items"
                                : lowCount + (lowCount == 1 ? " item is" : " items are")
                                  + " low on stock",
                        Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadMySales();
        loadLowStock();
    }

    private void loadMySales() {
        repo.salesReport("day", new ApiCallback<Models.SalesReport>() {
            @Override
            public void onSuccess(Models.SalesReport r) {
                if (isFinishing()) return;
                ((TextView) findViewById(R.id.txtMySales)).setText(Fmt.peso(r.totalSales));
                ((TextView) findViewById(R.id.txtMyCount)).setText(String.valueOf(r.txnCount));
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(EmployeeHomeActivity.this, message, status);
            }
        });
    }

    private void loadLowStock() {
        repo.listLowStock(new ApiCallback<List<Models.LowStockItem>>() {
            @Override
            public void onSuccess(List<Models.LowStockItem> list) {
                if (isFinishing()) return;
                List<Models.LowStockItem> items = list == null
                        ? new ArrayList<Models.LowStockItem>() : list;
                lowCount = items.size();

                TextView badge = findViewById(R.id.badgeLow);
                badge.setText(String.valueOf(lowCount));
                badge.setVisibility(lowCount == 0 ? View.GONE : View.VISIBLE);

                LinearLayout card = ChartHelper.cardOf(findViewById(R.id.lowHeading));
                ChartHelper.clear(card);
                if (items.isEmpty()) {
                    ChartHelper.empty(card, "Nothing is running low.");
                    return;
                }

                LayoutInflater inflater = LayoutInflater.from(EmployeeHomeActivity.this);
                for (int i = 0; i < items.size() && i < 3; i++) {
                    final Models.LowStockItem it = items.get(i);
                    View row = inflater.inflate(R.layout.item_running_low, card, false);
                    TextView letter = row.findViewById(R.id.txtLetter);
                    letter.setText(it.letter());
                    styleInitialBadge(letter, it.categoryName);
                    ImageLoader.bind(letter, it.imageUrl);
                    ((TextView) row.findViewById(R.id.txtName)).setText(it.name);
                    ((TextView) row.findViewById(R.id.txtLeft)).setText(
                            it.stockQty + " left · reorder at " + it.reorderLevel);

                    row.setOnClickListener(v -> {
                        Intent intent = new Intent(EmployeeHomeActivity.this, StockInActivity.class);
                        intent.putExtra("productId", it.id);
                        intent.putExtra("name", it.name);
                        intent.putExtra("barcode", it.barcode);
                        intent.putExtra("category", it.categoryName);
                        intent.putExtra("stock", it.stockQty);
                        intent.putExtra("reorder", it.reorderLevel);
                        startActivity(intent);
                    });
                    card.addView(row);
                }
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(EmployeeHomeActivity.this, message, status);
            }
        });
    }

    private void showPriceCheckBottomSheet() {
        final BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_price_check, null);
        dialog.setContentView(sheetView);

        ImageButton btnCloseSheet = sheetView.findViewById(R.id.btnCloseSheet);
        final EditText inputPriceSearch = sheetView.findViewById(R.id.inputPriceSearch);
        ImageButton btnScanPriceCheck = sheetView.findViewById(R.id.btnScanPriceCheck);
        final TextView txtResultCount = sheetView.findViewById(R.id.txtResultCount);
        final LinearLayout layoutResults = sheetView.findViewById(R.id.layoutPriceCheckResults);

        if (btnCloseSheet != null) btnCloseSheet.setOnClickListener(v -> dialog.dismiss());

        final Consumer<List<PriceCheckProduct>> renderResults = results -> {
            if (layoutResults == null) return;
            layoutResults.removeAllViews();
            if (txtResultCount != null) {
                txtResultCount.setText("Showing " + results.size()
                        + (results.size() == 1 ? " product" : " products"));
            }
            LayoutInflater inflater = getLayoutInflater();
            for (PriceCheckProduct p : results) {
                View row = inflater.inflate(
                        R.layout.item_price_check_result, layoutResults, false);
                TextView txtInitial = row.findViewById(R.id.txtInitial);
                TextView txtName = row.findViewById(R.id.txtProductName);
                TextView txtMeta = row.findViewById(R.id.txtProductMeta);
                TextView txtPrice = row.findViewById(R.id.txtProductPrice);
                TextView txtStock = row.findViewById(R.id.txtProductStock);

                txtInitial.setText(p.name.isEmpty() ? "P"
                        : p.name.substring(0, 1).toUpperCase(Locale.ROOT));
                styleInitialBadge(txtInitial, p.category);
                ImageLoader.bind(txtInitial, p.imageUrl);
                txtName.setText(p.name);
                txtMeta.setText(p.category + " · " + p.barcode);
                txtPrice.setText(Session.peso(p.price));
                txtStock.setText(p.stock + " in stock");
                txtStock.setTextColor(ContextCompat.getColor(this,
                        p.stock <= p.reorderLevel ? R.color.red : R.color.muted));
                layoutResults.addView(row);
            }
        };

        final List<PriceCheckProduct> all = new ArrayList<>();
        final Runnable applyFilter = () -> {
            String query = inputPriceSearch == null ? ""
                    : inputPriceSearch.getText().toString().toLowerCase(Locale.ROOT).trim();
            List<PriceCheckProduct> filtered = new ArrayList<>();
            for (PriceCheckProduct p : all) {
                if (p.name.toLowerCase(Locale.ROOT).contains(query)
                        || p.barcode.toLowerCase(Locale.ROOT).contains(query)
                        || p.category.toLowerCase(Locale.ROOT).contains(query)) {
                    filtered.add(p);
                }
            }
            renderResults.accept(filtered);
        };

        priceCheckInputField = inputPriceSearch;
        priceCheckApplyFilter = applyFilter;

        if (txtResultCount != null) txtResultCount.setText("Loading products...");
        if (layoutResults != null) layoutResults.removeAllViews();

        repo.listProducts(null, null, new ApiCallback<List<Models.Product>>() {
            @Override
            public void onSuccess(List<Models.Product> list) {
                all.clear();
                if (list != null) {
                    for (Models.Product p : list) {
                        all.add(new PriceCheckProduct(p.name, p.barcode, p.categoryName(),
                                p.price, p.stockQty, p.reorderLevel, p.imageUrl));
                    }
                }
                applyFilter.run();
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(EmployeeHomeActivity.this, message, status);
            }
        });

        if (inputPriceSearch != null) {
            inputPriceSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    applyFilter.run();
                }

                @Override
                public void afterTextChanged(Editable s) { }
            });
        }

        if (btnScanPriceCheck != null) {
            btnScanPriceCheck.setOnClickListener(v -> {
                ScanOptions options = new ScanOptions();
                options.setPrompt("Scan product barcode");
                options.setBeepEnabled(true);
                options.setOrientationLocked(false);
                priceCheckScanner.launch(options);
            });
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