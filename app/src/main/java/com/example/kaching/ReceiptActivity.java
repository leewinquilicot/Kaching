package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Receipt screen: shows the sale exactly as the DATABASE saved it (real receipt number, time, cashier
 * and amounts), and lets the crew share it or start a new sale.
 */
public class ReceiptActivity extends AppCompatActivity {

    private String storeName = "KaChing Store";
    private String receiptBody = "";   // everything under the store name (used by Share)

    /** Lines for the receipt, e.g. "2 x Siopao Asado            90.00". */
    static String buildItemsText(List<Models.SaleItem> items) {
        if (items == null) return "";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            Models.SaleItem it = items.get(i);
            String name = it.productName == null ? "" : it.productName;
            if (name.length() > 18) {
                name = name.substring(0, 18); // keep the columns straight
            }
            text.append(String.format(Locale.US, "%d x %-18s %8.2f", it.quantity, name, it.lineTotal));
            if (i < items.size() - 1) {
                text.append("\n");
            }
        }
        return text.toString();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_receipt);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        // 1. Read everything sent by PaymentActivity (these are the values the database saved)
        Intent data = getIntent();
        String txnNo = data.getStringExtra("txnNo");
        String itemsText = data.getStringExtra("itemsText");
        double vatable = data.getDoubleExtra("vatable", 0);
        double vat = data.getDoubleExtra("vat", 0);
        double discount = data.getDoubleExtra("discount", 0);
        double amountDue = data.getDoubleExtra("amountDue", 0);
        double paid = data.getDoubleExtra("paid", 0);
        double change = data.getDoubleExtra("change", 0);
        String method = data.getStringExtra("method");
        String createdAt = data.getStringExtra("createdAt");
        String cashier = data.getStringExtra("cashier");
        if (method == null) method = "Cash";
        if (itemsText == null) itemsText = "";
        if (cashier == null || cashier.trim().isEmpty()) cashier = Session.fullName;

        String dateTime;
        if (createdAt != null && !createdAt.isEmpty()) {
            dateTime = Fmt.parse(createdAt).format(DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US));
        } else {
            dateTime = new SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US).format(new Date());
        }

        // 2. Fill in the receipt
        ((TextView) findViewById(R.id.txtTxnNo)).setText("TXN " + txnNo);
        ((TextView) findViewById(R.id.txtDateCashier)).setText(dateTime + "   Cashier: " + cashier);
        ((TextView) findViewById(R.id.txtItems)).setText(itemsText);
        ((TextView) findViewById(R.id.txtVatable)).setText(Session.plain(vatable));
        ((TextView) findViewById(R.id.txtVat)).setText(Session.plain(vat));
        ((TextView) findViewById(R.id.txtDiscount)).setText(Session.plain(discount));
        ((TextView) findViewById(R.id.txtTotal)).setText(Session.peso(amountDue));
        ((TextView) findViewById(R.id.txtPaid)).setText(Session.plain(paid));
        ((TextView) findViewById(R.id.txtChange)).setText(Session.plain(change));

        // The receipt as plain text (used by Share)
        receiptBody = "TXN " + txnNo + "\n"
                + dateTime + "  Cashier: " + cashier + "\n\n"
                + itemsText + "\n\n"
                + "VATable sales: " + Session.plain(vatable) + "\n"
                + "VAT 12%: " + Session.plain(vat) + "\n"
                + "Discount: " + Session.plain(discount) + "\n"
                + "TOTAL: " + Session.peso(amountDue) + "\n"
                + method + ": " + Session.plain(paid) + "\n"
                + "Change: " + Session.plain(change) + "\n\n"
                + "Thank you, come again!";

        // 3. Store name and address come from the settings table (Admin can edit them in Profile)
        KaChingRepository.get(this).getSettings(new ApiCallback<Models.StoreSettings>() {
            @Override
            public void onSuccess(Models.StoreSettings s) {
                if (isFinishing()) return;
                String name = s.storeName == null || s.storeName.trim().isEmpty() ? "KaChing Store" : s.storeName;
                storeName = name;
                ((TextView) findViewById(R.id.txtStoreName)).setText(name);
                String address = ((s.storeBranch == null ? "" : s.storeBranch)
                        + (s.storeAddress == null || s.storeAddress.trim().isEmpty() ? "" : " · " + s.storeAddress)).trim();
                if (!address.isEmpty()) {
                    ((TextView) findViewById(R.id.txtStoreAddress)).setText(address);
                }
            }

            @Override
            public void onError(String message, int status) {
                // keep the default store name; the receipt itself is already complete
            }
        });

        // EVENT: Share -> opens Android's share sheet (Messenger, Gmail, etc.)
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, storeName + "\n" + receiptBody);
            startActivity(Intent.createChooser(share, "Share receipt"));
        });

        // EVENT: New sale -> go back to a fresh, empty Checkout
        findViewById(R.id.btnNewSale).setOnClickListener(v -> {
            Intent intent = new Intent(this, CheckoutActivity.class);
            // CLEAR_TOP closes Payment, Receipt and the old Checkout, then opens a new Checkout
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });
    }
}
