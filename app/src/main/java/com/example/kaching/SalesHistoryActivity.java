package com.example.kaching;

import android.app.DatePickerDialog;
import android.content.Intent;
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
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sales history. Employees see only their own transactions.
 * Includes "Export sales as CSV" button at the top of the list.
 */
public class SalesHistoryActivity extends AppCompatActivity {

    private LinearLayout txnListContainer;
    private TextView txtTotalSalesAmount, txtTotalSalesCount, txtVoidedCount, txtVoidedAmount;
    private EditText inputSearch;
    private final List<Models.Transaction> allTransactions = new ArrayList<>();
    private final List<Models.Transaction> displayedTransactions = new ArrayList<>();
    private KaChingRepository repo;

    private LocalDate currentFrom;
    private LocalDate currentTo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sales_history);
        UiHelper.fitSystemBars(this);
        NavHelper.setup(this);

        txnListContainer = findViewById(R.id.txnList);
        inputSearch = findViewById(R.id.inputSearch);
        findSummaryViews();

        TextView txtTitle = findViewById(R.id.txtTitle);
        TextView txtSubtitle = findViewById(R.id.txtSubtitle);
        if (Session.isAdmin) {
            txtTitle.setText("All transactions");
            txtSubtitle.setText("Showing sales of all crew");
        }

        repo = KaChingRepository.get(this);
        loadTransactions(Fmt.today(), Fmt.today().plusDays(1));

        if (inputSearch != null) {
            inputSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterTransactions(s.toString());
                }
                @Override public void afterTextChanged(Editable s) { }
            });
        }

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
            for (int i = 0; i < container.getChildCount(); i++) {
                View child = container.getChildAt(i);
                if (child instanceof LinearLayout) {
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

    private void loadTransactions(LocalDate from, LocalDate toExclusive) {
        currentFrom = from;
        currentTo = toExclusive;

        repo.listTransactions(from, toExclusive, null,
                new ApiCallback<List<Models.Transaction>>() {
                    @Override
                    public void onSuccess(List<Models.Transaction> list) {
                        if (isFinishing()) return;
                        allTransactions.clear();
                        if (list != null) allTransactions.addAll(list);
                        filterTransactions(inputSearch == null ? ""
                                : inputSearch.getText().toString());
                    }

                    @Override
                    public void onError(String message, int status) {
                        ApiUi.fail(SalesHistoryActivity.this, message, status);
                    }
                });
    }

    private void filterTransactions(String query) {
        displayedTransactions.clear();
        String q = query.toLowerCase().trim();
        if (q.isEmpty()) {
            displayedTransactions.addAll(allTransactions);
        } else {
            for (Models.Transaction t : allTransactions) {
                if (safe(t.transactionNo).toLowerCase().contains(q)
                        || safe(t.cashierName).toLowerCase().contains(q)
                        || safe(t.paymentMethod).toLowerCase().contains(q)
                        || safe(t.status).toLowerCase().contains(q)) {
                    displayedTransactions.add(t);
                }
            }
        }
        renderTransactionsList();
    }

    private void renderTransactionsList() {
        if (txnListContainer == null) return;
        txnListContainer.removeAllViews();

        addExportButton();

        LayoutInflater inflater = LayoutInflater.from(this);
        double totalSalesSum = 0;
        int activeSalesCount = 0;
        int voidedCount = 0;
        double voidedSum = 0;

        for (Models.Transaction txn : allTransactions) {
            if ("Voided".equalsIgnoreCase(txn.status)) {
                voidedCount++;
                voidedSum += txn.total;
            } else {
                activeSalesCount++;
                totalSalesSum += txn.total;
            }
        }

        if (txtTotalSalesAmount != null) txtTotalSalesAmount.setText(Session.peso(totalSalesSum));
        if (txtTotalSalesCount != null)
            txtTotalSalesCount.setText(activeSalesCount + (activeSalesCount == 1 ? " sale" : " sales"));
        if (txtVoidedCount != null) txtVoidedCount.setText(String.valueOf(voidedCount));
        if (txtVoidedAmount != null) txtVoidedAmount.setText(Session.peso(voidedSum));

        for (Models.Transaction txn : displayedTransactions) {
            View row = inflater.inflate(R.layout.item_transaction_row, txnListContainer, false);
            TextView txtTxnNo = row.findViewById(R.id.txtRowTxnNo);
            TextView txtSubtitle = row.findViewById(R.id.txtRowSubtitle);
            TextView txtTotal = row.findViewById(R.id.txtRowTotal);
            TextView txtBadge = row.findViewById(R.id.txtRowBadge);

            txtTxnNo.setText(safe(txn.transactionNo));
            int itemCount = txn.items == null ? 0 : txn.items.size();
            txtSubtitle.setText(formatDateTime(txn.createdAt) + " · "
                    + itemCount + (itemCount == 1 ? " item" : " items") + " · "
                    + safe(txn.paymentMethod));
            txtTotal.setText(Session.peso(txn.total));
            styleStatusBadge(txtBadge, safe(txn.status));

            row.setOnClickListener(v -> showTransactionDetailsBottomSheet(txn));
            txnListContainer.addView(row);
        }
    }

    private void addExportButton() {
        MaterialButton btn = new MaterialButton(this);
        btn.setText("Export sales as CSV");
        btn.setAllCaps(false);
        btn.setOnClickListener(v -> exportSales());

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(8), dp(16), dp(8));
        txnListContainer.addView(btn, 0, lp);
    }

    private void exportSales() {
        LocalDate from = currentFrom != null ? currentFrom : Fmt.today();
        LocalDate to = currentTo != null ? currentTo : from.plusDays(1);

        repo.exportMySales(from, to, new ApiCallback<List<Models.Transaction>>() {
            @Override
            public void onSuccess(List<Models.Transaction> list) {
                if (isFinishing()) return;
                if (list == null || list.isEmpty()) {
                    Toast.makeText(SalesHistoryActivity.this,
                            "There are no sales to export for this date range.",
                            Toast.LENGTH_SHORT).show();
                    return;
                }

                StringBuilder sb = new StringBuilder();
                sb.append("Receipt No,Date,Cashier,Payment,Status,Subtotal,VAT,Discount,Total,Paid,Change,Items\n");

                for (Models.Transaction t : list) {
                    StringBuilder items = new StringBuilder();
                    if (t.items != null) {
                        for (Models.SaleItem i : t.items) {
                            if (items.length() > 0) items.append("; ");
                            items.append(i.productName).append(" x").append(i.quantity)
                                    .append(" @ ").append(i.unitPrice);
                        }
                    }
                    sb.append(csv(t.transactionNo)).append(",")
                            .append(csv(t.createdAt)).append(",")
                            .append(csv(t.cashierName)).append(",")
                            .append(csv(t.paymentMethod)).append(",")
                            .append(csv(t.status)).append(",")
                            .append(t.subtotal).append(",")
                            .append(t.vatAmount).append(",")
                            .append(t.discountAmount).append(",")
                            .append(t.total).append(",")
                            .append(t.amountPaid).append(",")
                            .append(t.changeAmount).append(",")
                            .append(csv(items.toString())).append("\n");
                }

                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/csv");
                send.putExtra(Intent.EXTRA_SUBJECT, "KaChing sales export");
                send.putExtra(Intent.EXTRA_TEXT, sb.toString());
                startActivity(Intent.createChooser(send, "Export sales as CSV"));
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(SalesHistoryActivity.this, message, status);
            }
        });
    }

    private static String csv(String s) {
        if (s == null) s = "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static String formatDateTime(String iso) {
        if (iso == null || iso.isEmpty()) return "";
        try {
            OffsetDateTime odt = OffsetDateTime.parse(iso)
                    .atZoneSameInstant(ZoneId.of("Asia/Manila")).toOffsetDateTime();
            return odt.format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.US));
        } catch (Exception e) {
            return iso;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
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

    private void showTransactionDetailsBottomSheet(Models.Transaction txn) {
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

        txtSheetTxnNo.setText(safe(txn.transactionNo));
        styleStatusBadge(txtSheetStatus, safe(txn.status));
        txtSheetDateTime.setText(formatDateTime(txn.createdAt));
        txtSheetCashier.setText(safe(txn.cashierName));
        txtSheetPaymentMethod.setText(safe(txn.paymentMethod));

        layoutSheetItems.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        int count = 0;
        if (txn.items != null) {
            for (Models.SaleItem item : txn.items) {
                count++;
                View itemView = inflater.inflate(R.layout.item_transaction_product, layoutSheetItems, false);
                TextView txtQty = itemView.findViewById(R.id.txtQty);
                TextView txtProductName = itemView.findViewById(R.id.txtProductName);
                TextView txtUnitPrice = itemView.findViewById(R.id.txtUnitPrice);
                TextView txtLineTotal = itemView.findViewById(R.id.txtLineTotal);
                txtQty.setText(item.quantity + "x");
                txtProductName.setText(safe(item.productName));
                txtUnitPrice.setText("@ " + Session.peso(item.unitPrice) + " each");
                txtLineTotal.setText(Session.peso(item.lineTotal));
                layoutSheetItems.addView(itemView);
            }
        }

        txtSheetItemHeader.setText("Itemized Products (" + count + ")");
        txtSheetVatable.setText(Session.peso(txn.subtotal));
        txtSheetVat.setText(Session.peso(txn.vatAmount));
        if (txn.discountAmount > 0) {
            layoutSheetDiscountRow.setVisibility(View.VISIBLE);
            txtSheetDiscount.setText("-" + Session.peso(txn.discountAmount));
        } else {
            layoutSheetDiscountRow.setVisibility(View.GONE);
        }
        txtSheetTotal.setText(Session.peso(txn.total));
        txtSheetPaid.setText(Session.peso(txn.amountPaid));
        txtSheetChange.setText(Session.peso(txn.changeAmount));

        btnCloseSheet.setOnClickListener(v -> dialog.dismiss());

        if (Session.isAdmin) {
            layoutAdminSection.setVisibility(View.VISIBLE);
            if ("Voided".equalsIgnoreCase(txn.status)) {
                btnVoidTransaction.setEnabled(false);
                btnVoidTransaction.setText("Transaction Already Voided");
                btnVoidTransaction.setAlpha(0.6f);
            } else {
                btnVoidTransaction.setEnabled(true);
                btnVoidTransaction.setText("Void Transaction");
                btnVoidTransaction.setAlpha(1.0f);
                btnVoidTransaction.setOnClickListener(v ->
                        showVoidConfirmationDialog(txn, txtSheetStatus, btnVoidTransaction));
            }
        } else {
            layoutAdminSection.setVisibility(View.GONE);
        }

        dialog.show();
    }

    private void showVoidConfirmationDialog(Models.Transaction txn, TextView txtSheetStatus,
                                            Button btnVoidTransaction) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Void Transaction?")
                .setMessage("Are you sure you want to void transaction " + txn.transactionNo + "?")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Void Transaction", (dialog, which) -> {
                    repo.voidTransaction(txn.transactionNo, new ApiCallback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            txn.status = "Voided";
                            Toast.makeText(SalesHistoryActivity.this,
                                    "Transaction " + txn.transactionNo + " voided",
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