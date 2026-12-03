package com.example.kaching;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Sales history. Employees see only their own transactions.
 * Displays list of transactions and opens a Material BottomSheet with full details when clicked.
 */
public class SalesHistoryActivity extends AppCompatActivity {

    private LinearLayout txnListContainer;
    private TextView txtTotalSalesAmount, txtTotalSalesCount, txtVoidedCount, txtVoidedAmount;
    private EditText inputSearch;

    private final List<Transaction> allTransactions = new ArrayList<>();
    private List<Transaction> displayedTransactions = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sales_history);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);

        txnListContainer = findViewById(R.id.txnList);
        inputSearch = findViewById(R.id.inputSearch);

        // Summary view references
        findSummaryViews();

        // Admins see everyone's sales, employees only their own
        TextView txtTitle = findViewById(R.id.txtTitle);
        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        if (Session.isAdmin) {
            txtTitle.setText("All transactions");
            txtSubtitle.setText("Showing sales of all crew");
        }

        // Setup sample mock data
        initSampleData();

        // Render list
        renderTransactionsList();

        // Search listener
        if (inputSearch != null) {
            inputSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterTransactions(s.toString());
                }

                @Override
                public void afterTextChanged(Editable s) { }
            });
        }

        // EVENT: date chips (Today / Yesterday / This week / Pick date)
        TextView[] chips = {
                findViewById(R.id.chip0), findViewById(R.id.chip1),
                findViewById(R.id.chip2), findViewById(R.id.chip3)
        };
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                UiHelper.selectChip(chips, index);
                Toast.makeText(this, "Showing: " + chips[index].getText(), Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void findSummaryViews() {
        TextView chip0 = findViewById(R.id.chip0);
        if (chip0 == null) return;
        View parent1 = (View) chip0.getParent();
        if (parent1 == null) return;
        View parent2 = (View) parent1.getParent();
        if (parent2 == null) return;
        View parent3 = (View) parent2.getParent();
        if (parent3 instanceof LinearLayout) {
            LinearLayout container = (LinearLayout) parent3;
            // The summary row is the child after HorizontalScrollView (index 2)
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                if (child instanceof LinearLayout && child.getId() != R.id.txnList && child.getId() != R.id.appBar) {
                    LinearLayout row = (LinearLayout) child;
                    if (row.getChildCount() == 2 && row.getChildAt(0) instanceof LinearLayout) {
                        LinearLayout cardTotal = (LinearLayout) row.getChildAt(0);
                        LinearLayout cardVoided = (LinearLayout) row.getChildAt(1);

                        if (cardTotal.getChildCount() >= 3) {
                            txtTotalSalesAmount = (TextView) cardTotal.getChildAt(1);
                            txtTotalSalesCount = (TextView) cardTotal.getChildAt(2);
                        }
                        if (cardVoided.getChildCount() >= 3) {
                            txtVoidedCount = (TextView) cardVoided.getChildAt(1);
                            txtVoidedAmount = (TextView) cardVoided.getChildAt(2);
                        }
                        break;
                    }
                }
            }
        }
    }

    private void initSampleData() {
        allTransactions.clear();

        // 1. KC-20261201-0043
        allTransactions.add(new Transaction(
                "KC-20261201-0043",
                "Dec 1, 2026 · 2:31 PM",
                "Maria Santos",
                "Cash",
                "Completed",
                Arrays.asList(
                        new TransactionItem("Alaska Evaporated Milk 250ml", 2, 35.00),
                        new TransactionItem("Great Taste White Coffee 30g", 1, 14.00),
                        new TransactionItem("Century Tuna Flakes 180g", 1, 55.00),
                        new TransactionItem("Piattos Cheese 85g", 1, 40.00),
                        new TransactionItem("San Miguel Pale Pilsen 330ml", 1, 60.00)
                ),
                213.39, 25.61, 0.00, 239.00, 250.00, 11.00
        ));

        // 2. KC-20261201-0041
        allTransactions.add(new Transaction(
                "KC-20261201-0041",
                "Dec 1, 2026 · 2:12 PM",
                "Juan Dela Cruz",
                "E-wallet",
                "Completed",
                List.of(
                        new TransactionItem("Coca-Cola Original 1.5L", 2, 59.00)
                ),
                105.36, 12.64, 0.00, 118.00, 118.00, 0.00
        ));

        // 3. KC-20261201-0038
        allTransactions.add(new Transaction(
                "KC-20261201-0038",
                "Dec 1, 2026 · 1:47 PM",
                "Maria Santos",
                "SC/PWD",
                "Discounted",
                Arrays.asList(
                        new TransactionItem("Lucky Me Instant Noodle 55g", 1, 15.00),
                        new TransactionItem("Eden Cheese 165g", 2, 75.00),
                        new TransactionItem("Bear Brand Powdered Milk 330g", 1, 35.00)
                ),
                178.57, 0.00, 35.71, 142.86, 150.00, 7.14
        ));

        // 4. KC-20261201-0035
        allTransactions.add(new Transaction(
                "KC-20261201-0035",
                "Dec 1, 2026 · 1:20 PM",
                "Juan Dela Cruz",
                "Cash",
                "Voided",
                List.of(
                        new TransactionItem("Nova Multigrain Chips 78g", 1, 50.00)
                ),
                44.64, 5.36, 0.00, 50.00, 50.00, 0.00
        ));

        // 5. KC-20261201-0031
        allTransactions.add(new Transaction(
                "KC-20261201-0031",
                "Dec 1, 2026 · 12:58 PM",
                "Maria Santos",
                "Card",
                "Completed",
                Arrays.asList(
                        new TransactionItem("C2 Green Tea Apple 500ml", 3, 32.00),
                        new TransactionItem("Datu Puti Soy Sauce 1L", 2, 45.00),
                        new TransactionItem("Silver Swan Vinegar 1L", 2, 40.00),
                        new TransactionItem("SkyFlakes Crackers 250g", 2, 60.00),
                        new TransactionItem("Safeguard Pure White 130g", 1, 55.00),
                        new TransactionItem("Cream Silk Conditioner 180ml", 1, 45.25)
                ),
                434.15, 52.10, 0.00, 486.25, 486.25, 0.00
        ));

        // 6. KC-20261201-0027
        allTransactions.add(new Transaction(
                "KC-20261201-0027",
                "Dec 1, 2026 · 12:31 PM",
                "Maria Santos",
                "Cash",
                "Completed",
                Arrays.asList(
                        new TransactionItem("Nescafe 3in1 Original 28g", 2, 14.00),
                        new TransactionItem("Milo Chocolate Malt 300g", 1, 115.00),
                        new TransactionItem("Rebisco Sandwich Crackers", 1, 60.00)
                ),
                181.25, 21.75, 0.00, 203.00, 500.00, 297.00
        ));

        displayedTransactions = new ArrayList<>(allTransactions);
    }

    private void filterTransactions(String query) {
        displayedTransactions.clear();
        String q = query.toLowerCase().trim();
        if (q.isEmpty()) {
            displayedTransactions.addAll(allTransactions);
        } else {
            for (Transaction t : allTransactions) {
                if (t.getTxnNo().toLowerCase().contains(q)
                        || t.getCashier().toLowerCase().contains(q)
                        || t.getPaymentMethod().toLowerCase().contains(q)
                        || t.getStatus().toLowerCase().contains(q)) {
                    displayedTransactions.add(t);
                }
            }
        }
        renderTransactionsList();
    }

    private void renderTransactionsList() {
        if (txnListContainer == null) return;
        txnListContainer.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(this);
        double totalSalesSum = 0;
        int activeSalesCount = 0;
        int voidedCount = 0;
        double voidedSum = 0;

        for (Transaction txn : allTransactions) {
            if ("Voided".equalsIgnoreCase(txn.getStatus())) {
                voidedCount++;
                voidedSum += txn.getTotal();
            } else {
                activeSalesCount++;
                totalSalesSum += txn.getTotal();
            }
        }

        // Update summary headers
        if (txtTotalSalesAmount != null) txtTotalSalesAmount.setText(Session.peso(totalSalesSum));
        if (txtTotalSalesCount != null) txtTotalSalesCount.setText(activeSalesCount + (activeSalesCount == 1 ? " sale" : " sales"));
        if (txtVoidedCount != null) txtVoidedCount.setText(String.valueOf(voidedCount));
        if (txtVoidedAmount != null) txtVoidedAmount.setText(Session.peso(voidedSum));

        for (Transaction txn : displayedTransactions) {
            View row = createTransactionRow(inflater, txn);
            txnListContainer.addView(row);
        }
    }

    private View createTransactionRow(LayoutInflater inflater, Transaction txn) {
        View row = inflater.inflate(R.layout.item_transaction_row, txnListContainer, false);

        TextView txtTxnNo = row.findViewById(R.id.txtRowTxnNo);
        TextView txtSubtitle = row.findViewById(R.id.txtRowSubtitle);
        TextView txtTotal = row.findViewById(R.id.txtRowTotal);
        TextView txtBadge = row.findViewById(R.id.txtRowBadge);

        txtTxnNo.setText(txn.getTxnNo());
        int itemCount = txn.getItems().size();
        String itemText = itemCount + (itemCount == 1 ? " item" : " items");
        txtSubtitle.setText(extractTime(txn.getDateTime()) + " · " + itemText + " · " + txn.getPaymentMethod());
        txtTotal.setText(Session.peso(txn.getTotal()));

        styleStatusBadge(txtBadge, txn.getStatus());

        row.setOnClickListener(v -> showTransactionDetailsBottomSheet(txn));
        return row;
    }

    private String extractTime(String dateTime) {
        if (dateTime != null && dateTime.contains("·")) {
            return dateTime.split("·")[1].trim();
        }
        return dateTime;
    }

    private void styleStatusBadge(TextView badge, String status) {
        badge.setText(status);
        if ("Voided".equalsIgnoreCase(status)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.red_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.red));
        } else if ("Discounted".equalsIgnoreCase(status)) {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.orange_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.orange_text));
        } else {
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.green_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
        }
    }

    /**
     * Shows Material Bottom Sheet with complete Transaction Details.
     */
    private void showTransactionDetailsBottomSheet(Transaction txn) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.bottom_sheet_transaction_details, null);
        dialog.setContentView(sheetView);

        TextView txtSheetTxnNo = sheetView.findViewById(R.id.txtSheetTxnNo);
        TextView txtSheetStatus = sheetView.findViewById(R.id.txtSheetStatus);
        ImageButton btnCloseSheet = sheetView.findViewById(R.id.btnCloseSheet);

        TextView txtSheetDateTime = sheetView.findViewById(R.id.txtSheetDateTime);
        TextView txtSheetCashier = sheetView.findViewById(R.id.txtSheetCashier);
        TextView txtSheetPaymentMethod = sheetView.findViewById(R.id.txtSheetPaymentMethod);
        TextView txtSheetItemHeader = sheetView.findViewById(R.id.txtSheetItemHeader);

        LinearLayout layoutSheetItems = sheetView.findViewById(R.id.layoutSheetItems);

        TextView txtSheetVatable = sheetView.findViewById(R.id.txtSheetVatable);
        TextView txtSheetVat = sheetView.findViewById(R.id.txtSheetVat);
        LinearLayout layoutSheetDiscountRow = sheetView.findViewById(R.id.layoutSheetDiscountRow);
        TextView txtSheetDiscount = sheetView.findViewById(R.id.txtSheetDiscount);
        TextView txtSheetTotal = sheetView.findViewById(R.id.txtSheetTotal);
        TextView txtSheetPaid = sheetView.findViewById(R.id.txtSheetPaid);
        TextView txtSheetChange = sheetView.findViewById(R.id.txtSheetChange);

        LinearLayout layoutAdminSection = sheetView.findViewById(R.id.layoutAdminSection);
        Button btnVoidTransaction = sheetView.findViewById(R.id.btnVoidTransaction);

        // Bind data
        txtSheetTxnNo.setText(txn.getTxnNo());
        styleStatusBadge(txtSheetStatus, txn.getStatus());

        txtSheetDateTime.setText(txn.getDateTime());
        txtSheetCashier.setText(txn.getCashier());
        txtSheetPaymentMethod.setText(txn.getPaymentMethod());

        // Itemized products list
        layoutSheetItems.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (TransactionItem item : txn.getItems()) {
            View itemView = inflater.inflate(R.layout.item_transaction_product, layoutSheetItems, false);
            TextView txtQty = itemView.findViewById(R.id.txtQty);
            TextView txtProductName = itemView.findViewById(R.id.txtProductName);
            TextView txtUnitPrice = itemView.findViewById(R.id.txtUnitPrice);
            TextView txtLineTotal = itemView.findViewById(R.id.txtLineTotal);

            txtQty.setText(item.getQuantity() + "x");
            txtProductName.setText(item.getName());
            txtUnitPrice.setText("@ " + Session.peso(item.getUnitPrice()) + " each");
            txtLineTotal.setText(Session.peso(item.getLineTotal()));

            layoutSheetItems.addView(itemView);
        }

        int totalCount = txn.getItems().size();
        txtSheetItemHeader.setText("Itemized Products (" + totalCount + ")");

        // Breakdown totals
        txtSheetVatable.setText(Session.peso(txn.getVatable()));
        txtSheetVat.setText(Session.peso(txn.getVat()));

        if (txn.getDiscount() > 0) {
            layoutSheetDiscountRow.setVisibility(View.VISIBLE);
            txtSheetDiscount.setText("-" + Session.peso(txn.getDiscount()));
        } else {
            layoutSheetDiscountRow.setVisibility(View.GONE);
        }

        txtSheetTotal.setText(Session.peso(txn.getTotal()));
        txtSheetPaid.setText(Session.peso(txn.getPaid()));
        txtSheetChange.setText(Session.peso(txn.getChange()));

        // Close button
        btnCloseSheet.setOnClickListener(v -> dialog.dismiss());

        // Admin Void Action
        if (Session.isAdmin) {
            layoutAdminSection.setVisibility(View.VISIBLE);
            if ("Voided".equalsIgnoreCase(txn.getStatus())) {
                btnVoidTransaction.setEnabled(false);
                btnVoidTransaction.setText("Transaction Already Voided");
                btnVoidTransaction.setAlpha(0.6f);
            } else {
                btnVoidTransaction.setEnabled(true);
                btnVoidTransaction.setText("Void Transaction");
                btnVoidTransaction.setAlpha(1.0f);
                btnVoidTransaction.setOnClickListener(v -> showVoidConfirmationDialog(txn, txtSheetStatus, btnVoidTransaction));
            }
        } else {
            layoutAdminSection.setVisibility(View.GONE);
        }

        dialog.show();
    }

    /**
     * Shows Material confirmation dialog before voiding a transaction.
     */
    private void showVoidConfirmationDialog(Transaction txn, TextView txtSheetStatus, Button btnVoidTransaction) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Void Transaction?")
                .setMessage("Are you sure you want to void transaction " + txn.getTxnNo() + "? This action will mark the transaction as voided.")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Void Transaction", (dialog, which) -> {
                    // Perform mock void state update
                    txn.setStatus("Voided");

                    Toast.makeText(this, "Transaction " + txn.getTxnNo() + " has been voided", Toast.LENGTH_LONG).show();

                    // Update BottomSheet UI
                    styleStatusBadge(txtSheetStatus, "Voided");
                    btnVoidTransaction.setEnabled(false);
                    btnVoidTransaction.setText("Transaction Already Voided");
                    btnVoidTransaction.setAlpha(0.6f);

                    // Refresh Activity list view
                    renderTransactionsList();
                    dialog.dismiss();
                })
                .show();
    }
}
