package com.example.kaching;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Button;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checkout / cart screen. The products come from Supabase:
 *  - type a barcode or part of a name in the search box and press Enter (the keyboard's search key)
 *  - one match (or an exact barcode) goes straight into the cart; several matches open a list to pick from
 *  - an empty search + Enter lists every product
 * The receipt number in the green bar is a preview; the real one is given when the sale is saved.
 * Stock is checked here (you cannot add more than what is in stock) AND again by the database when you pay.
 *
 * Every time the cart changes we call refreshCart(), which redraws all rows and recomputes the totals.
 */
public class CheckoutActivity extends AppCompatActivity {

    // Colors for the letter tile of each item (background, letter); repeated when the cart is longer
    private static final int[] TILE_BG = {
            R.color.orange_tint, R.color.brown_tint, R.color.blue_tint, R.color.red_tint};
    private static final int[] TILE_TEXT = {
            R.color.orange_text, R.color.brown_text, R.color.blue_text, R.color.red};

    private KaChingRepository repo;
    private final ArrayList<Models.CartItem> cart = new ArrayList<>();

    // Views we update often
    private LinearLayout cartContainer;
    private TextView txtCartCount, txtVatable, txtVat, txtTotal, txtSubtitle;
    private EditText inputSearch;
    private Button btnCharge;

    // Current totals
    private double total = 0;
    private int itemCount = 0;
    private String txnNoPreview = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this); // bottom menu
        repo = KaChingRepository.get(this);

        cartContainer = findViewById(R.id.cartContainer);
        txtCartCount = findViewById(R.id.txtCartCount);
        txtVatable = findViewById(R.id.txtVatable);
        txtVat = findViewById(R.id.txtVat);
        txtTotal = findViewById(R.id.txtTotal);
        btnCharge = findViewById(R.id.btnCharge);
        txtSubtitle = findViewById(R.id.txtSubtitle);
        inputSearch = findViewById(R.id.inputSearch);

        // Setup offline warning banner helper state (online by default)
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnCharge);

        // Receipt number preview in the green bar, e.g. KC-20261201-0043 (from the database)
        txtSubtitle.setText("Getting receipt number...");
        loadReceiptNumberPreview();

        // EVENT: Back arrow and X both leave the sale
        findViewById(R.id.btnBack).setOnClickListener(v -> leaveSale());
        findViewById(R.id.btnCancelSale).setOnClickListener(v -> leaveSale());

        // EVENT: camera button (a barcode scanner library is not installed yet)
        findViewById(R.id.btnToggleScanner).setOnClickListener(v ->
                Toast.makeText(this, "Camera scanning is not installed yet. Type the barcode or the "
                        + "product name below and press Enter.", Toast.LENGTH_LONG).show());

        // EVENT: Enter / search key in the search box -> look the product up in the database
        inputSearch.setSingleLine(true);
        inputSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        inputSearch.setOnEditorActionListener((v, actionId, event) -> {
            searchAndAdd(inputSearch.getText().toString().trim());
            return true;
        });

        // EVENT: Clear all
        findViewById(R.id.btnClearAll).setOnClickListener(v -> {
            cart.clear();
            refreshCart();
        });

        // EVENT: Charge button -> open Payment and pass the cart (product ids + quantities)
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

        refreshCart(); // draw the (empty) cart the first time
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

    // ============================================================ FIND PRODUCTS

    /** Looks the text up in the database (name or barcode) and adds the product to the cart. */
    private void searchAndAdd(final String text) {
        repo.listProducts(text.isEmpty() ? null : text, null, new ApiCallback<List<Models.Product>>() {
            @Override
            public void onSuccess(List<Models.Product> list) {
                if (isFinishing()) return;
                if (list == null || list.isEmpty()) {
                    Toast.makeText(CheckoutActivity.this,
                            text.isEmpty() ? "There are no products yet." : "No product found for \"" + text + "\"",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                // an exact barcode, or only one match -> straight into the cart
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

    /** Several matches: let the cashier tap the right one. */
    private void showProductPicker(final List<Models.Product> list) {
        String[] labels = new String[list.size()];
        for (int i = 0; i < labels.length; i++) {
            Models.Product p = list.get(i);
            labels[i] = p.name + "  ·  " + Session.peso(p.price) + "  ·  "
                    + (p.stockQty <= 0 ? "OUT OF STOCK" : p.stockQty + " in stock");
        }
        new AlertDialog.Builder(this)
                .setTitle("Choose product")
                .setItems(labels, (dialog, which) -> addToCart(list.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Adds one piece (or one more piece) of the product, never more than what is in stock. */
    private void addToCart(Models.Product p) {
        if (p.stockQty <= 0) {
            Toast.makeText(this, p.name + " is out of stock.", Toast.LENGTH_SHORT).show();
            return;
        }
        for (Models.CartItem c : cart) {
            if (c.product.id == p.id) {
                if (c.qty + 1 > p.stockQty) {
                    Toast.makeText(this, "Only " + p.stockQty + " of " + p.name + " in stock.",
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

    /**
     * Closes the sale screen.
     * If this screen was opened from the bottom menu, the home screen was already
     * closed, so we open it again first (otherwise Back would exit the app).
     */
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

    // ================================================================= THE CART

    /** Redraws every cart row and recomputes subtotal, VAT and total. */
    private void refreshCart() {
        cartContainer.removeAllViews();
        total = 0;
        itemCount = 0;

        for (int i = 0; i < cart.size(); i++) {
            final Models.CartItem item = cart.get(i);

            // Make one row from item_cart.xml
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

            // Fill in the row
            txtLetter.setText(item.product.name.substring(0, 1).toUpperCase(Locale.ROOT));
            txtLetter.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, TILE_BG[i % TILE_BG.length])));
            txtLetter.setTextColor(ContextCompat.getColor(this, TILE_TEXT[i % TILE_TEXT.length]));
            txtName.setText(item.product.name);
            txtUnitPrice.setText(Session.peso(item.product.price) + " each");
            txtLineTotal.setText(Session.peso(lineTotal));
            txtQty.setText(String.valueOf(item.qty));

            // EVENT: + button (cannot go above the stock)
            btnPlus.setOnClickListener(v -> {
                if (item.qty + 1 > item.product.stockQty) {
                    Toast.makeText(this, "Only " + item.product.stockQty + " in stock.", Toast.LENGTH_SHORT).show();
                    return;
                }
                item.qty++;
                refreshCart();
            });

            // EVENT: - button (removes the item when it reaches 0)
            btnMinus.setOnClickListener(v -> {
                item.qty--;
                if (item.qty <= 0) cart.remove(item);
                refreshCart();
            });

            // EVENT: trash button
            btnRemove.setOnClickListener(v -> {
                cart.remove(item);
                refreshCart();
            });

            cartContainer.addView(row);
            total = total + lineTotal;
            itemCount = itemCount + item.qty;
        }

        // Prices are VAT-inclusive, so: VATable = total / 1.12 and VAT = total - VATable
        double vatable = Models.round2(total / 1.12);
        double vat = Models.round2(total - vatable);

        txtCartCount.setText("CART · " + itemCount + (itemCount == 1 ? " ITEM" : " ITEMS"));
        txtVatable.setText(Session.peso(vatable));
        txtVat.setText(Session.peso(vat));
        txtTotal.setText(Session.peso(total));
        btnCharge.setText("Charge " + Session.peso(total));
        btnCharge.setEnabled(itemCount > 0); // can't charge an empty cart
    }
}
