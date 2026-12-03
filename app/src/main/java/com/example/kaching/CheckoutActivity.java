package com.example.kaching;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * Checkout / cart screen.
 *
 * The cart is kept in simple lists (one list per piece of information).
 * Item number i is: names.get(i), prices.get(i), quantities.get(i) ...
 *
 * Every time the cart changes we call refreshCart(), which redraws all rows
 * and recomputes the totals.
 *
 * LATER: when ZXing scans a barcode, look up the product in Supabase
 * and add it to these lists, then call refreshCart().
 */
public class CheckoutActivity extends AppCompatActivity {

    // ----- Sample cart (in memory) -----
    private final ArrayList<String> names = new ArrayList<>(Arrays.asList(
            "Siopao Asado", "Iced Coffee 350ml", "Bottled Water 500ml", "Hotdog Sandwich"));
    private final ArrayList<Double> prices = new ArrayList<>(Arrays.asList(
            45.00, 65.00, 25.00, 59.00));
    private final ArrayList<Integer> quantities = new ArrayList<>(Arrays.asList(
            2, 1, 1, 1));
    // Colors for the letter tile of each item (background, letter)
    private final ArrayList<Integer> tileColors = new ArrayList<>(Arrays.asList(
            R.color.orange_tint, R.color.brown_tint, R.color.blue_tint, R.color.red_tint));
    private final ArrayList<Integer> letterColors = new ArrayList<>(Arrays.asList(
            R.color.orange_text, R.color.brown_text, R.color.blue_text, R.color.red));

    // Views we update often
    private LinearLayout cartContainer;
    private TextView txtCartCount, txtVatable, txtVat, txtTotal;
    private Button btnCharge;

    // Current totals
    private double total = 0;
    private int itemCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this); // bottom menu

        cartContainer = findViewById(R.id.cartContainer);
        txtCartCount = findViewById(R.id.txtCartCount);
        txtVatable = findViewById(R.id.txtVatable);
        txtVat = findViewById(R.id.txtVat);
        txtTotal = findViewById(R.id.txtTotal);
        btnCharge = findViewById(R.id.btnCharge);

        // Setup offline warning banner helper state (online by default)
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnCharge);

        // Transaction number in the green bar, e.g. KC-20261201-0043
        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        txtSubtitle.setText(makeTransactionNumber());

        // EVENT: Back arrow and X both leave the sale
        findViewById(R.id.btnBack).setOnClickListener(v -> leaveSale());
        findViewById(R.id.btnCancelSale).setOnClickListener(v -> leaveSale());

        // EVENT: camera button (scanner comes later with ZXing)
        findViewById(R.id.btnToggleScanner).setOnClickListener(v ->
                Toast.makeText(this, "Barcode scanner (ZXing) will be added here", Toast.LENGTH_SHORT).show());

        // EVENT: Enter key in the search box
        EditText inputSearch = findViewById(R.id.inputSearch);
        inputSearch.setOnEditorActionListener((v, actionId, event) -> {
            Toast.makeText(this, "Searching: " + inputSearch.getText(), Toast.LENGTH_SHORT).show();
            return true;
        });

        // EVENT: Clear all
        findViewById(R.id.btnClearAll).setOnClickListener(v -> {
            names.clear();
            prices.clear();
            quantities.clear();
            tileColors.clear();
            letterColors.clear();
            refreshCart();
        });

        // EVENT: Charge button -> open Payment and pass the cart details
        btnCharge.setOnClickListener(v -> {
            Intent intent = new Intent(this, PaymentActivity.class);
            intent.putExtra("total", total);
            intent.putExtra("itemCount", itemCount);
            intent.putExtra("itemsText", buildReceiptLines());
            intent.putExtra("txnNo", txtSubtitle.getText().toString());
            startActivity(intent);
        });

        refreshCart(); // draw the cart the first time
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

    /** Redraws every cart row and recomputes subtotal, VAT and total. */
    private void refreshCart() {
        cartContainer.removeAllViews();
        total = 0;
        itemCount = 0;

        for (int i = 0; i < names.size(); i++) {
            final int index = i; // the click listeners below need a "final" copy of i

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

            String name = names.get(i);
            double price = prices.get(i);
            int qty = quantities.get(i);
            double lineTotal = price * qty;

            // Fill in the row
            txtLetter.setText(name.substring(0, 1));
            txtLetter.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, tileColors.get(i))));
            txtLetter.setTextColor(ContextCompat.getColor(this, letterColors.get(i)));
            txtName.setText(name);
            txtUnitPrice.setText(Session.peso(price) + " each");
            txtLineTotal.setText(Session.peso(lineTotal));
            txtQty.setText(String.valueOf(qty));

            // EVENT: + button
            btnPlus.setOnClickListener(v -> {
                quantities.set(index, quantities.get(index) + 1);
                refreshCart();
            });

            // EVENT: - button (removes the item when it reaches 0)
            btnMinus.setOnClickListener(v -> {
                int newQty = quantities.get(index) - 1;
                if (newQty <= 0) {
                    removeItem(index);
                } else {
                    quantities.set(index, newQty);
                }
                refreshCart();
            });

            // EVENT: trash button
            btnRemove.setOnClickListener(v -> {
                removeItem(index);
                refreshCart();
            });

            cartContainer.addView(row);

            total = total + lineTotal;
            itemCount = itemCount + qty;
        }

        // Prices are VAT-inclusive, so: VATable = total / 1.12 and VAT = total - VATable
        double vatable = total / 1.12;
        double vat = total - vatable;

        txtCartCount.setText("CART · " + itemCount + (itemCount == 1 ? " ITEM" : " ITEMS"));
        txtVatable.setText(Session.peso(vatable));
        txtVat.setText(Session.peso(vat));
        txtTotal.setText(Session.peso(total));
        btnCharge.setText("Charge " + Session.peso(total));
        btnCharge.setEnabled(itemCount > 0); // can't charge an empty cart
    }

    /** Removes item number "index" from every list. */
    private void removeItem(int index) {
        names.remove(index);
        prices.remove(index);
        quantities.remove(index);
        tileColors.remove(index);
        letterColors.remove(index);
    }

    /** Lines for the receipt, e.g. "2 x Siopao Asado        90.00". */
    private String buildReceiptLines() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (name.length() > 18) {
                name = name.substring(0, 18); // keep the columns straight
            }
            double lineTotal = prices.get(i) * quantities.get(i);
            text.append(String.format(Locale.US, "%d x %-18s %8.2f", quantities.get(i), name, lineTotal));
            if (i < names.size() - 1) {
                text.append("\n");
            }
        }
        return text.toString();
    }

    /** Builds KC-yyyyMMdd-0043 from today's date and the counter in Session. */
    private String makeTransactionNumber() {
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
        return String.format(Locale.US, "KC-%s-%04d", today, Session.nextTransactionNumber);
    }
}
