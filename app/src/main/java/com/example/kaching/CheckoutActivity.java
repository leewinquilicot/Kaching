package com.example.kaching;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checkout / cart screen. Camera button opens ZXing barcode scanner.
 */
public class CheckoutActivity extends AppCompatActivity {

    private static final int[] TILE_BG = {
            R.color.orange_tint, R.color.brown_tint,
            R.color.blue_tint, R.color.red_tint
    };
    private static final int[] TILE_TEXT = {
            R.color.orange_text, R.color.brown_text,
            R.color.blue_text, R.color.red
    };

    private KaChingRepository repo;
    private final ArrayList<Models.CartItem> cart = new ArrayList<>();

    private LinearLayout cartContainer;
    private TextView txtCartCount, txtVatable, txtVat, txtTotal, txtSubtitle;
    private EditText inputSearch;
    private Button btnCharge;

    private double total = 0;
    private int itemCount = 0;
    private String txnNoPreview = "";

    private ActivityResultLauncher<ScanOptions> barcodeLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);
        UiHelper.fitSystemBars(this);
        NavHelper.setup(this);

        repo = KaChingRepository.get(this);

        cartContainer = findViewById(R.id.cartContainer);
        txtCartCount = findViewById(R.id.txtCartCount);
        txtVatable = findViewById(R.id.txtVatable);
        txtVat = findViewById(R.id.txtVat);
        txtTotal = findViewById(R.id.txtTotal);
        btnCharge = findViewById(R.id.btnCharge);
        txtSubtitle = findViewById(R.id.txtSubtitle);
        inputSearch = findViewById(R.id.inputSearch);

        UiHelper.setOfflineBannerVisible(this, false, R.id.btnCharge);

        barcodeLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null && !result.getContents().trim().isEmpty()) {
                String code = result.getContents().trim();
                inputSearch.setText(code);
                searchAndAdd(code);
            }
        });

        txtSubtitle.setText("Getting receipt number...");
        loadReceiptNumberPreview();

        findViewById(R.id.btnBack).setOnClickListener(v -> leaveSale());
        findViewById(R.id.btnCancelSale).setOnClickListener(v -> leaveSale());

        findViewById(R.id.btnToggleScanner).setOnClickListener(v -> {
            ScanOptions options = new ScanOptions();
            options.setPrompt("Scan product barcode");
            options.setBeepEnabled(true);
            options.setOrientationLocked(false);
            barcodeLauncher.launch(options);
        });

        inputSearch.setSingleLine(true);
        inputSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        inputSearch.setOnEditorActionListener((v, actionId, event) -> {
            searchAndAdd(inputSearch.getText().toString().trim());
            return true;
        });

        findViewById(R.id.btnClearAll).setOnClickListener(v -> {
            cart.clear();
            refreshCart();
        });

        btnCharge.setOnClickListener(v -> {
            int n = cart.size();
            long[] ids = new long[n];
            int[] quantities = new int[n];
            String[] names = new String[n];
            double[] prices = new double[n];
            for (int i = 0; i < n; i++) {
                Models.CartItem c = cart.get(i);
                ids[i] = c.product.id;
                quantities[i] = c.qty;
                names[i] = c.product.name;
                prices[i] = c.product.price;
            }
            Intent intent = new Intent(this, PaymentActivity.class);
            intent.putExtra("total", total);
            intent.putExtra("itemCount", itemCount);
            intent.putExtra("txnNo", txnNoPreview);
            intent.putExtra("productIds", ids);
            intent.putExtra("quantities", quantities);
            intent.putExtra("names", names);
            intent.putExtra("unitPrices", prices);
            startActivity(intent);
        });

        refreshCart();
    }

    private void loadReceiptNumberPreview() {
        repo.nextTransactionNo(new ApiCallback<String>() {
            @Override
            public void onSuccess(String no) {
                if (isFinishing()) return;
                txnNoPreview = no == null ? "" : no;
                txtSubtitle.setText(txnNoPreview);
            }

            @Override
            public void onError(String message, int status) {
                txtSubtitle.setText("New sale");
                ApiUi.fail(CheckoutActivity.this, message, status);
            }
        });
    }

    private void searchAndAdd(final String text) {
        repo.listProducts(text.isEmpty() ? null : text, null,
                new ApiCallback<List<Models.Product>>() {
                    @Override
                    public void onSuccess(List<Models.Product> list) {
                        if (isFinishing()) return;
                        if (list == null || list.isEmpty()) {
                            Toast.makeText(CheckoutActivity.this,
                                    text.isEmpty() ? "There are no products yet."
                                            : "No product found for \"" + text + "\"",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        for (Models.Product p : list) {
                            if (!text.isEmpty() && text.equals(p.barcode)) {
                                addToCart(p);
                                return;
                            }
                        }
                        if (list.size() == 1) {
                            addToCart(list.get(0));
                        } else {
                            showProductPicker(list);
                        }
                    }

                    @Override
                    public void onError(String message, int status) {
                        ApiUi.fail(CheckoutActivity.this, message, status);
                    }
                });
    }

    private void showProductPicker(final List<Models.Product> list) {
        String[] labels = new String[list.size()];
        for (int i = 0; i < labels.length; i++) {
            Models.Product p = list.get(i);
            labels[i] = p.name + " · " + Session.peso(p.price) + " · "
                    + (p.stockQty <= 0 ? "OUT OF STOCK" : p.stockQty + " in stock");
        }
        new AlertDialog.Builder(this)
                .setTitle("Choose product")
                .setItems(labels, (dialog, which) -> addToCart(list.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addToCart(Models.Product p) {
        if (p.stockQty <= 0) {
            Toast.makeText(this, p.name + " is out of stock.", Toast.LENGTH_SHORT).show();
            return;
        }
        for (Models.CartItem c : cart) {
            if (c.product.id == p.id) {
                if (c.qty + 1 > p.stockQty) {
                    Toast.makeText(this,
                            "Only " + p.stockQty + " of " + p.name + " in stock.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                c.qty++;
                inputSearch.setText("");
                refreshCart();
                return;
            }
        }
        cart.add(new Models.CartItem(p, 1));
        inputSearch.setText("");
        refreshCart();
    }

    private void leaveSale() {
        if (isTaskRoot()) {
            if (Session.isAdmin) {
                startActivity(new Intent(this, AdminHomeActivity.class));
            } else {
                startActivity(new Intent(this, EmployeeHomeActivity.class));
            }
        }
        finish();
    }

    private void refreshCart() {
        cartContainer.removeAllViews();
        total = 0;
        itemCount = 0;

        for (int i = 0; i < cart.size(); i++) {
            final Models.CartItem item = cart.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_cart, cartContainer, false);

            TextView txtLetter = row.findViewById(R.id.txtLetter);
            TextView txtName = row.findViewById(R.id.txtName);
            TextView txtUnitPrice = row.findViewById(R.id.txtUnitPrice);
            TextView txtLineTotal = row.findViewById(R.id.txtLineTotal);
            TextView txtQty = row.findViewById(R.id.txtQty);
            ImageButton btnMinus = row.findViewById(R.id.btnMinus);
            ImageButton btnPlus = row.findViewById(R.id.btnPlus);
            ImageButton btnRemove = row.findViewById(R.id.btnRemove);

            double lineTotal = item.lineTotal();

            txtLetter.setText(item.product.name.substring(0, 1).toUpperCase(Locale.ROOT));
            txtLetter.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, TILE_BG[i % TILE_BG.length])));
            txtLetter.setTextColor(ContextCompat.getColor(this, TILE_TEXT[i % TILE_TEXT.length]));
            txtName.setText(item.product.name);
            txtUnitPrice.setText(Session.peso(item.product.price) + " each");
            txtLineTotal.setText(Session.peso(lineTotal));
            txtQty.setText(String.valueOf(item.qty));

            btnPlus.setOnClickListener(v -> {
                if (item.qty + 1 > item.product.stockQty) {
                    Toast.makeText(this,
                            "Only " + item.product.stockQty + " in stock.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                item.qty++;
                refreshCart();
            });

            btnMinus.setOnClickListener(v -> {
                item.qty--;
                if (item.qty <= 0) cart.remove(item);
                refreshCart();
            });

            btnRemove.setOnClickListener(v -> {
                cart.remove(item);
                refreshCart();
            });

            cartContainer.addView(row);
            total = total + lineTotal;
            itemCount = itemCount + item.qty;
        }

        double vatable = Models.round2(total / 1.12);
        double vat = Models.round2(total - vatable);

        txtCartCount.setText("CART · " + itemCount + (itemCount == 1 ? " ITEM" : " ITEMS"));
        txtVatable.setText(Session.peso(vatable));
        txtVat.setText(Session.peso(vat));
        txtTotal.setText(Session.peso(total));
        btnCharge.setText("Charge " + Session.peso(total));
        btnCharge.setEnabled(itemCount > 0);
    }
}