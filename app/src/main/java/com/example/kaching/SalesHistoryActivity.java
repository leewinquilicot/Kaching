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

import android.app.DatePickerDialog;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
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
    private KaChingRepository repo;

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
        repo = KaChingRepository.get(this);
        loadTransactions(Fmt.today(), Fmt.today().plusDays(1)); // starts on "Today"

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

        // EVENT: date chips (Today / Yesterday / This week / Pick date) -> reload from the database
        TextView[] chips = {
                findViewById(R.id.chip0), findViewById(R.id.chip1),
                findViewById(R.id.chip2), findViewById(R.id.chip3)
        };
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                LocalDate today = Fmt.today();
                if (index == 0) {
                    UiHelper.selectChip(chips, 0);
                    loadTransactions(today, today.plusDays(1));
                } else if (index == 1) {
                    UiHelper.selectChip(chips, 1);
                    loadTransactions(today.minusDays(1), today);
                } else if (index == 2) {
                    UiHelper.selectChip(chips, 2);
                    LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                    loadTransactions(monday, monday.plusDays(7));
                } else {
                    new DatePickerDialog(this, (picker, year, month, day) -> {
                        UiHelper.selectChip(chips, 3);
                        LocalDate picked = LocalDate.of(year, month + 1, day);
                        loadTransactions(picked, picked.plusDays(1));
                    }, today.getYear(), today.getMonthValue() - 1, today.getDayOfMonth()).show();
                }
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

    /** Loads the transactions of one date range from Supabase (Admin: everyone's, Employee: own only). */
    private void loadTransactions(LocalDate from, LocalDate toExclusive) {
        repo.listTransactions(from, toExclusive, null, new ApiCallback<List<Models.Transaction>>() {
            @Override
            public void onSuccess(List<Models.Transaction> list) {
                if (isFinishing()) return;
                allTransactions.clear();
                if (list != null) {
                    for (Models.Transaction t : list) allTransactions.add(toLocal(t));
                }
                filterTransactions(inputSearch == null ? "" : inputSearch.getText().toString());
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(SalesHistoryActivity.this, message, status);
            }
        });
    }

    /** Database transaction -> the object this screen already knows how to draw. */
    private Transaction toLocal(Models.Transaction t) {
        List<TransactionItem> items = new ArrayList<>();
        if (t.items != null) {
            for (Models.SaleItem i : t.items) {
                items.add(new TransactionItem(i.productName, i.quantity, i.unitPrice));
            }
        }
        ZonedDateTime z = Fmt.parse(t.createdAt);
        String when = z.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)) + " · " + Fmt.time(t.createdAt);
        return new Transaction(t.transactionNo, when,
                t.cashierName == null ? "Unknown" : t.cashierName,
                t.paymentMethod, t.status, items,
                t.subtotal, t.vatAmount, t.discountAmount, t.total, t.amountPaid, t.changeAmount);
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
                    repo.voidTransaction(txn.getTxnNo(), new ApiCallback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            txn.setStatus("Voided");
                            Toast.makeText(SalesHistoryActivity.this,
                                    "Transaction " + txn.getTxnNo() + " has been voided (stock returned)",
                                    Toast.LENGTH_LONG).show();
                            styleStatusBadge(txtSheetStatus, "Voided");
                            btnVoidTransaction.setEnabled(false);
                            btnVoidTransaction.setText("Transaction Already Voided");
                            btnVoidTransaction.setAlpha(0.6f);
                            renderTransactionsList();
                        }

                        @Override
                        public void onError(String message, int status) {
                            ApiUi.fail(SalesHistoryActivity.this, message, status);
                        }
                    });
                    dialog.dismiss();
                })
                .show();
    }
}
