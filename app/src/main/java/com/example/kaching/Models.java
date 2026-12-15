package com.example.kaching;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** this is Models.java, All the data classes the app receives from Supabase. */
public final class Models {
    private Models() {}

    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    // ------------------------------------------------------------------ AUTH
    public static class AuthResponse {
        @SerializedName("access_token")  public String accessToken;
        @SerializedName("refresh_token") public String refreshToken;
        @SerializedName("expires_in")    public long expiresIn;
        @SerializedName("user")          public AuthUser user;
    }

    public static class AuthUser {
        @SerializedName("id")    public String id;
        @SerializedName("email") public String email;
    }

    // --------------------------------------------------------------- PROFILES
    public static class Profile {
        @SerializedName("id")         public String id;
        @SerializedName("full_name")  public String fullName;
        @SerializedName("email")      public String email;
        @SerializedName("role")       public String role;        // "admin" | "employee"
        @SerializedName("is_active")  public boolean isActive;
        @SerializedName("created_at") public String createdAt;

        public boolean isAdmin() { return "admin".equals(role); }

        /** "Maria Santos" -> "MS" */
        public String initials() {
            if (fullName == null || fullName.trim().isEmpty()) return "?";
            String[] parts = fullName.trim().split("\\s+");
            String s = parts[0].substring(0, 1);
            if (parts.length > 1) s += parts[parts.length - 1].substring(0, 1);
            return s.toUpperCase(Locale.ROOT);
        }
    }

    // ------------------------------------------------------------- CATEGORIES
    public static class Category {
        @SerializedName("id")            public long id;
        @SerializedName("category_name") public String name;
    }

    public static class CategoryRef {
        @SerializedName("category_name") public String name;
    }

    // --------------------------------------------------------------- PRODUCTS
    public static class Product {
        @SerializedName("id")            public long id;
        @SerializedName("barcode")       public String barcode;
        @SerializedName("name")          public String name;
        @SerializedName("category_id")   public Long categoryId;
        @SerializedName("price")         public double price;          // VAT-inclusive
        @SerializedName("stock_qty")     public int stockQty;
        @SerializedName("reorder_level") public int reorderLevel;
        @SerializedName("image_url")     public String imageUrl;
        @SerializedName("categories")    public CategoryRef category;  // joined
        @SerializedName("product_costs") public JsonElement costRaw;   // joined (Admin only)

        public String categoryName() { return category == null || category.name == null ? "Uncategorized" : category.name; }
        public boolean isLow()       { return stockQty <= reorderLevel; }
        public String letter()       { return name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT); }

        /** Cost price. Returns null for Employees (the database hides it from them). */
        public Double cost() {
            if (costRaw == null || costRaw.isJsonNull()) return null;
            JsonObject o = null;
            if (costRaw.isJsonObject()) {
                o = costRaw.getAsJsonObject();
            } else if (costRaw.isJsonArray() && costRaw.getAsJsonArray().size() > 0
                    && costRaw.getAsJsonArray().get(0).isJsonObject()) {
                o = costRaw.getAsJsonArray().get(0).getAsJsonObject();
            }
            if (o == null || !o.has("cost") || o.get("cost").isJsonNull()) return null;
            return o.get("cost").getAsDouble();
        }
    }

    // ------------------------------------------------------------------- CART
    /** Lives only on the phone while the cashier is ringing up a sale. */
    public static class CartItem {
        public Product product;
        public int qty;

        public CartItem(Product product, int qty) {
            this.product = product;
            this.qty = qty;
        }

        public double lineTotal() { return round2(product.price * qty); }
    }

    /** Amounts shown on the cart / payment screens (mirrors the database math). */
    public static class Totals {
        public double total;     // sum of line totals (VAT-inclusive)
        public double vatable;   // VATable sales
        public double vat;       // 12% VAT (0 when SC/PWD)
        public double discount;  // SC/PWD discount
        public double due;       // what the customer must pay
    }

    // ----------------------------------------------------------- TRANSACTIONS
    public static class SaleItem {
        @SerializedName("id")             public long id;
        @SerializedName("transaction_id") public long transactionId;
        @SerializedName("product_id")     public Long productId;
        @SerializedName("product_name")   public String productName;
        @SerializedName("quantity")       public int quantity;
        @SerializedName("unit_price")     public double unitPrice;
        @SerializedName("line_total")     public double lineTotal;
    }

    public static class Transaction {
        @SerializedName("id")              public long id;
        @SerializedName("transaction_no")  public String transactionNo;
        @SerializedName("employee_id")     public String employeeId;
        @SerializedName("cashier_name")    public String cashierName;
        @SerializedName("created_at")      public String createdAt;
        @SerializedName("subtotal")        public double subtotal;        // VATable sales
        @SerializedName("vat_amount")      public double vatAmount;
        @SerializedName("discount_amount") public double discountAmount;
        @SerializedName("total")           public double total;
        @SerializedName("amount_paid")     public double amountPaid;
        @SerializedName("change_amount")   public double changeAmount;
        @SerializedName("payment_method")  public String paymentMethod;   // Cash | E-wallet | Card
        @SerializedName("status")          public String status;          // Completed | Discounted | Voided
        @SerializedName("transaction_items") public List<SaleItem> items = new ArrayList<>();

        public boolean isVoided()     { return "Voided".equals(status); }
        public boolean isDiscounted() { return "Discounted".equals(status); }

        /** Total pieces sold (the "5 items" label). */
        public int itemCount() {
            int n = 0;
            if (items != null) for (SaleItem i : items) n += i.quantity;
            return n;
        }
    }

    // -------------------------------------------------------------- INVENTORY
    public static class LowStockItem {
        @SerializedName("id")            public long id;
        @SerializedName("barcode")       public String barcode;
        @SerializedName("name")          public String name;
        @SerializedName("category_name") public String categoryName;
        @SerializedName("price")         public double price;
        @SerializedName("stock_qty")     public int stockQty;
        @SerializedName("reorder_level") public int reorderLevel;

        public String letter() { return name == null || name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT); }
    }

    public static class InventoryLog {
        @SerializedName("id")           public long id;
        @SerializedName("product_id")   public Long productId;
        @SerializedName("product_name") public String productName;
        @SerializedName("change_qty")   public int changeQty;     // + stock-in, - removed
        @SerializedName("reason")       public String reason;     // Stock-in | Damaged | Expired | Count Correction
        @SerializedName("note")         public String note;
        @SerializedName("user_name")    public String userName;
        @SerializedName("created_at")   public String createdAt;
    }

    // ---------------------------------------------------------------- REPORTS
    public static class BestSeller {
        @SerializedName("name")    public String name;
        @SerializedName("qty")     public int qty;
        @SerializedName("revenue") public double revenue;
    }

    public static class HourPoint {
        @SerializedName("hour")  public int hour;      // 0-23
        @SerializedName("total") public double total;
    }

    public static class DayPoint {
        @SerializedName("day")   public String day;    // "2026-11-23"
        @SerializedName("total") public double total;
    }

    public static class NamePoint {
        @SerializedName("name")  public String name;
        @SerializedName("total") public double total;
    }

    /** Result of sales_report(): simple numbers (works for Employees too - own sales only). */
    public static class SalesReport {
        @SerializedName("label")        public String label;
        @SerializedName("total_sales")  public double totalSales;
        @SerializedName("txn_count")    public int txnCount;
        @SerializedName("avg_sale")     public double avgSale;
        @SerializedName("best_sellers") public List<BestSeller> bestSellers = new ArrayList<>();
    }

    /** Result of admin_report(): everything for the Admin Home and Reports screens. */
    public static class AdminReport {
        @SerializedName("label")            public String label;
        @SerializedName("total_sales")      public double totalSales;
        @SerializedName("txn_count")        public int txnCount;
        @SerializedName("avg_sale")         public double avgSale;
        @SerializedName("prev_total_sales") public double prevTotalSales;
        @SerializedName("change_pct")       public Double changePct;     // null when there is no previous data
        @SerializedName("hourly")           public List<HourPoint> hourly = new ArrayList<>();
        @SerializedName("daily")            public List<DayPoint> daily = new ArrayList<>();
        @SerializedName("by_category")      public List<NamePoint> byCategory = new ArrayList<>();
        @SerializedName("by_employee")      public List<NamePoint> byEmployee = new ArrayList<>();
        @SerializedName("best_sellers")     public List<BestSeller> bestSellers = new ArrayList<>();
    }

    // --------------------------------------------------------------- SETTINGS
    public static class Setting {
        @SerializedName("key")   public String key;
        @SerializedName("value") public String value;
    }

    public static class StoreSettings {
        public String storeName    = "KaChing Store";
        public String storeBranch  = "";
        public String storeAddress = "";
        public double scPwdRate    = 0.20;

        public static StoreSettings from(List<Setting> list) {
            StoreSettings s = new StoreSettings();
            if (list == null) return s;
            for (Setting x : list) {
                if ("store_name".equals(x.key))          s.storeName = x.value;
                else if ("store_branch".equals(x.key))   s.storeBranch = x.value;
                else if ("store_address".equals(x.key))  s.storeAddress = x.value;
                else if ("sc_pwd_discount_rate".equals(x.key)) {
                    try { s.scPwdRate = Double.parseDouble(x.value); } catch (NumberFormatException ignored) { }
                }
            }
            return s;
        }
    }
}