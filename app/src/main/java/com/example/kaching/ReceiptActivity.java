package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Receipt screen: shows the finished sale and lets the crew share it or start a new sale. */
public class ReceiptActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_receipt);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        // 1. Read everything sent by PaymentActivity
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
        if (method == null) method = "Cash";

        String dateTime = new SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US).format(new Date());
        String cashier = Session.fullName;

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
        String receiptText = "KaChing Store\n"
                + "TXN " + txnNo + "\n"
                + dateTime + "  Cashier: " + cashier + "\n\n"
                + itemsText + "\n\n"
                + "VATable sales: " + Session.plain(vatable) + "\n"
                + "VAT 12%: " + Session.plain(vat) + "\n"
                + "Discount: " + Session.plain(discount) + "\n"
                + "TOTAL: " + Session.peso(amountDue) + "\n"
                + method + ": " + Session.plain(paid) + "\n"
                + "Change: " + Session.plain(change) + "\n\n"
                + "Thank you, come again!";

        // EVENT: Share -> opens Android's share sheet (Messenger, Gmail, etc.)
        findViewById(R.id.btnShare).setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, receiptText);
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
