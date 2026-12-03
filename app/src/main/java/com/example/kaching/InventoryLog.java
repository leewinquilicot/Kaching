package com.example.kaching;

public class InventoryLog {
    private final String id;
    private final String productName;
    private final int quantityChange; // e.g. +48 or -2
    private final String movementType; // "Stock-in", "Damaged", "Expired", "Count Correction"
    private final String staffName;
    private final String timestamp;

    public InventoryLog(String id, String productName, int quantityChange, String movementType, String staffName, String timestamp) {
        this.id = id;
        this.productName = productName;
        this.quantityChange = quantityChange;
        this.movementType = movementType;
        this.staffName = staffName;
        this.timestamp = timestamp;
    }

    public String getId() {
        return id;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantityChange() {
        return quantityChange;
    }

    public String getMovementType() {
        return movementType;
    }

    public String getStaffName() {
        return staffName;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public boolean isStockIn() {
        return quantityChange > 0 || "Stock-in".equalsIgnoreCase(movementType);
    }
}
