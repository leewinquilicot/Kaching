package com.example.kaching;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

/**
 * Payment screen.
 *  - Senior Citizen / PWD switch: smoothly reveals ID field, removes 12% VAT, then takes 20% off
 *  - Payment method: Cash, E-wallet or Card (E-wallet/Card are only recorded)
 *  - Amount received: a TextWatcher recomputes the change while typing
 */
public class PaymentActivity extends AppCompatActivity {

    // Received from CheckoutActivity
    private double total;
    private int itemCount;
    private String itemsText, txnNo;

    // Computed here
    private double amountDue, vatable, vat, discount;
    private boolean discountOn = false;
    private String method = "Cash";

    // Views
    private TextView txtAmountDue, txtDueNote, txtChange;
    private EditText inputPaid, inputDiscountId;
    private LinearLayout methodCash, methodEwallet, methodCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment);
        UiHelper.fitSystemBars(this); // keep content below the status bar

        // Setup offline warning banner helper state (online by default)
        UiHelper.setOfflineBannerVisible(this, false, R.id.btnConfirm);

        // 1. Read the values sent by Checkout (default values are only for testing)
        total = getIntent().getDoubleExtra("total", 239.00);
        itemCount = getIntent().getIntExtra("itemCount", 5);
        itemsText = getIntent().getStringExtra("itemsText");
        txnNo = getIntent().getStringExtra("txnNo");
        if (itemsText == null) itemsText = "";
        if (txnNo == null) txnNo = "KC-00000000-0000";

        // 2. Find the views
        txtAmountDue = findViewById(R.id.txtAmountDue);
        txtDueNote = findViewById(R.id.txtDueNote);
        txtChange = findViewById(R.id.txtChange);
        inputPaid = findViewById(R.id.inputPaid);
        inputDiscountId = findViewById(R.id.inputDiscountId);
        methodCash = findViewById(R.id.methodCash);
        methodEwallet = findViewById(R.id.methodEwallet);
        methodCard = findViewById(R.id.methodCard);
        MaterialSwitch switchDiscount = findViewById(R.id.switchDiscount);
        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        txtSubtitle.setText(txnNo);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // EVENT: Senior Citizen / PWD switch with smooth reveal
        switchDiscount.setOnCheckedChangeListener((buttonView, isChecked) -> {
            discountOn = isChecked;
            if (isChecked) {
                inputDiscountId.setVisibility(View.VISIBLE);
                inputDiscountId.setAlpha(0f);
                inputDiscountId.animate().alpha(1f).setDuration(200).start();
            } else {
                inputDiscountId.animate().alpha(0f).setDuration(200)
                        .withEndAction(() -> inputDiscountId.setVisibility(View.GONE))
                        .start();
                inputDiscountId.setText("");
            }
            computeAmountDue();
        });

        // EVENT: payment method boxes
        methodCash.setOnClickListener(v -> selectMethod("Cash"));
        methodEwallet.setOnClickListener(v -> selectMethod("E-wallet"));
        methodCard.setOnClickListener(v -> selectMethod("Card"));

        // EVENT: typing in "Amount received" -> recompute the change right away
        inputPaid.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                computeChange();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        // EVENT: quick amount buttons
        findViewById(R.id.btnExact).setOnClickListener(v -> setPaid(amountDue));
        findViewById(R.id.btn250).setOnClickListener(v -> setPaid(250));
        findViewById(R.id.btn300).setOnClickListener(v -> setPaid(300));
        findViewById(R.id.btn500).setOnClickListener(v -> setPaid(500));
        findViewById(R.id.btn1000).setOnClickListener(v -> setPaid(1000));

        // EVENT: Confirm payment
        findViewById(R.id.btnConfirm).setOnClickListener(v -> confirmPayment());

        computeAmountDue(); // first computation
    }

    /** Computes VAT, discount and the amount the customer must pay. */
    private void computeAmountDue() {
        vatable = total / 1.12;  // price without VAT

        if (discountOn) {
            // Senior Citizen / PWD: VAT exempt, then 20% off the VAT-exclusive price
            vat = 0;
            discount = vatable * 0.20;
            amountDue = vatable - discount;
            txtDueNote.setText("VAT exempt · 20% SC/PWD discount applied");
        } else {
            vat = total - vatable;
            discount = 0;
            amountDue = total;
            txtDueNote.setText(itemCount + (itemCount == 1 ? " item" : " items") + " · VAT included");
        }

        txtAmountDue.setText(Session.peso(amountDue));

        // E-wallet and Card always pay the exact amount
        if (!method.equals("Cash")) {
            setPaid(amountDue);
        }
        computeChange();
    }

    /** Change = amount received - amount due. Shows red if not enough. */
    private void computeChange() {
        double paid = readPaid();
        double change = paid - amountDue;

        if (change < 0) {
            txtChange.setText("Short " + Session.peso(-change));
            txtChange.setTextColor(ContextCompat.getColor(this, R.color.red));
        } else {
            txtChange.setText(Session.peso(change));
            txtChange.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
        }
    }

    /** Reads the number typed in "Amount received". Returns 0 if it is empty or not a number. */
    private double readPaid() {
        String text = inputPaid.getText().toString().replace(",", "").trim();
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Puts an amount in the "Amount received" box (this also triggers the TextWatcher). */
    private void setPaid(double amount) {
        inputPaid.setText(String.format(Locale.US, "%.2f", amount));
        inputPaid.setSelection(inputPaid.getText().length());
    }

    /** Highlights the chosen payment method box. */
    private void selectMethod(String chosen) {
        method = chosen;
        styleMethodBox(methodCash, chosen.equals("Cash"));
        styleMethodBox(methodEwallet, chosen.equals("E-wallet"));
        styleMethodBox(methodCard, chosen.equals("Card"));

        // Only cash needs the amount typed in; others pay exactly
        inputPaid.setEnabled(chosen.equals("Cash"));
        if (!chosen.equals("Cash")) {
            setPaid(amountDue);
        }
    }

    /** Green border + green text when selected, grey border when not. */
    private void styleMethodBox(LinearLayout box, boolean selected) {
        ImageView icon = (ImageView) box.getChildAt(0);
        TextView label = (TextView) box.getChildAt(1);
        int color = ContextCompat.getColor(this, selected ? R.color.green : R.color.ink);

        box.setBackgroundResource(selected ? R.drawable.bg_change_box : R.drawable.bg_input);
        icon.setImageTintList(ColorStateList.valueOf(color));
        label.setTextColor(color);
    }

    /** Checks everything, then opens the Receipt screen. */
    private void confirmPayment() {
        // SC/PWD needs an ID number
        if (discountOn && inputDiscountId.getText().toString().trim().isEmpty()) {
            inputDiscountId.setError("Enter the Senior Citizen / PWD ID number");
            inputDiscountId.requestFocus();
            return;
        }

        double paid = readPaid();
        // round to centavos to avoid tiny decimal errors (e.g. 170.7099999)
        if (Math.round(paid * 100) < Math.round(amountDue * 100)) {
            Toast.makeText(this, "Amount received is not enough", Toast.LENGTH_SHORT).show();
            return;
        }

        // TODO Supabase: save the transaction + items here, deduct the stock,
        // and only open the receipt when the server says it worked.
        Session.nextTransactionNumber++;

        Intent intent = new Intent(this, ReceiptActivity.class);
        intent.putExtra("txnNo", txnNo);
        intent.putExtra("itemsText", itemsText);
        intent.putExtra("vatable", vatable);
        intent.putExtra("vat", vat);
        intent.putExtra("discount", discount);
        intent.putExtra("amountDue", amountDue);
        intent.putExtra("paid", paid);
        intent.putExtra("change", paid - amountDue);
        intent.putExtra("method", method);
        startActivity(intent);
    }
}
