package com.example.kaching;

import java.util.ArrayList;
import java.util.List;

public class Transaction {
    private final String txnNo;
    private final String dateTime;
    private final String cashier;
    private final String paymentMethod;
    private String status; // "Completed", "Discounted", "Voided"
    private final List<TransactionItem> items;
    private final double vatable;
    private final double vat;
    private final double discount;
    private final double total;
    private final double paid;
    private final double change;

    public Transaction(String txnNo, String dateTime, String cashier, String paymentMethod, String status,
                       List<TransactionItem> items, double vatable, double vat, double discount,
                       double total, double paid, double change) {
        this.txnNo = txnNo;
        this.dateTime = dateTime;
        this.cashier = cashier;
        this.paymentMethod = paymentMethod;
        this.status = status;
        this.items = items != null ? items : new ArrayList<>();
        this.vatable = vatable;
        this.vat = vat;
        this.discount = discount;
        this.total = total;
        this.paid = paid;
        this.change = change;
    }

    public String getTxnNo() {
        return txnNo;
    }

    public String getDateTime() {
        return dateTime;
    }

    public String getCashier() {
        return cashier;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<TransactionItem> getItems() {
        return items;
    }

    public double getVatable() {
        return vatable;
    }

    public double getVat() {
        return vat;
    }

    public double getDiscount() {
        return discount;
    }

    public double getTotal() {
        return total;
    }

    public double getPaid() {
        return paid;
    }

    public double getChange() {
        return change;
    }
}
