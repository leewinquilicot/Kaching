package com.example.kaching;

import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * THE ONLY CLASS YOUR SCREENS NEED TO TALK TO.
 *
 *   KaChingRepository repo = KaChingRepository.get(this);
 *   repo.listProducts(null, null, new ApiCallback<List<Models.Product>>() { ... });
 *
 * Every method is asynchronous and answers on the UI thread through an ApiCallback.
 * What each person is allowed to see/do is enforced by the database (RLS), not here.
 */
public class KaChingRepository {

    private static volatile KaChingRepository instance;

    public static KaChingRepository get(Context context) {
        if (instance == null) {
            synchronized (KaChingRepository.class) {
                if (instance == null) instance = new KaChingRepository(context.getApplicationContext());
            }
        }
        return instance;
    }

    private static final String PRODUCT_SELECT = "*,categories(category_name),product_costs(cost)";
    private static final String TXN_SELECT     = "*,transaction_items(*)";

    private final SupabaseApi api;
    private final SessionManager session;

    private KaChingRepository(Context context) {
        ApiClient client = ApiClient.get(context);
        this.api = client.api();
        this.session = client.session();
    }

    public SessionManager session() { return session; }

    // ------------------------------------------------------------ small helpers
    private static Map<String, String> q(String... keyValues) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) m.put(keyValues[i], keyValues[i + 1]);
        return m;
    }

    private static <A, B> ApiCallback<A> map(final ApiCallback<B> cb, final Function<A, B> fn) {
        return new ApiCallback<A>() {
            @Override public void onSuccess(A result) { cb.onSuccess(fn.apply(result)); }
            @Override public void onError(String message, int status) { cb.onError(message, status); }
        };
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim().replaceAll("[,()*%\\\\]", " ");
    }

    // =====================================================================
    // AUTH
    // =====================================================================

    /**
     * Log in. On success the session is saved and you get the user's Profile
     * (profile.role tells you which menu to show: "admin" or "employee").
     * Deactivated accounts are rejected here.
     */
    public void login(String email, String password, final ApiCallback<Models.Profile> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("email", email == null ? "" : email.trim());
        b.addProperty("password", password == null ? "" : password);

        ApiClient.run(api.signIn("password", b), new ApiCallback<Models.AuthResponse>() {
            @Override
            public void onSuccess(Models.AuthResponse auth) {
                if (auth == null || auth.user == null) {
                    cb.onError("Login failed. Please try again.", -1);
                    return;
                }
                session.saveTokens(auth.accessToken, auth.refreshToken);
                loadProfile(auth.user.id, cb);
            }

            @Override
            public void onError(String message, int status) {
                String lower = message == null ? "" : message.toLowerCase(Locale.ROOT);
                if (lower.contains("confirm")) {
                    cb.onError(message, status);                       // "Email not confirmed"
                } else if (status == 400 || status == 422) {
                    cb.onError("Wrong email or password. Please try again.", status);
                } else if (status == 401) {
                    cb.onError("The app's Supabase URL or key looks wrong. Check SupabaseConfig.java.", status);
                } else {
                    cb.onError(message, status);
                }
            }
        });
    }

    // =====================================================================
    // CREATE ACCOUNTS (Admin)
    // =====================================================================

    /**
     * Creates a login in Supabase Auth. The new account starts INACTIVE (nobody can use it until an
         * Admin runs createAccount / activate_account). Your own login is NOT touched.
     * The result is Supabase's answer (it contains the new user's id).
     */
    public void signUp(String fullName, String email, String password, ApiCallback<JsonObject> cb) {
        JsonObject data = new JsonObject();
        data.addProperty("full_name", fullName == null ? "" : fullName.trim());
        JsonObject b = new JsonObject();
        b.addProperty("email", email == null ? "" : email.trim());
        b.addProperty("password", password == null ? "" : password);
        b.add("data", data);
        ApiClient.run(api.signUp(b), cb);
    }

    /**
     * Admin only: creates a new Employee / Admin account in one step.
     * role = "employee" | "admin".
     * The callback value is true when the new person can log in right away, false when Supabase still
     * requires email confirmation (turn "Confirm email" off in Authentication settings).
     */
    public void createAccount(final String fullName, String email, String password, final String role,
                              final ApiCallback<Boolean> cb) {
        signUp(fullName, email, password, new ApiCallback<JsonObject>() {
            @Override
            public void onSuccess(JsonObject answer) {
                final String userId = idFromSignUp(answer);
                final boolean canLoginNow = answer != null && answer.has("access_token");
                if (userId == null) {
                    cb.onError("The account could not be created. Please try again.", -1);
                    return;
                }
                JsonObject b = new JsonObject();
                b.addProperty("p_user_id", userId);
                b.addProperty("p_full_name", fullName == null ? "" : fullName.trim());
                b.addProperty("p_role", role);
                ApiClient.run(api.activateAccount(b), new ApiCallback<ResponseBody>() {
                    @Override
                    public void onSuccess(ResponseBody r) {
                        cb.onSuccess(canLoginNow);
                    }

                    @Override
                    public void onError(String message, int status) {
                        cb.onError(message, status);
                    }
                });
            }

            @Override
            public void onError(String message, int status) {
                cb.onError(message, status);
            }
        });
    }

    /** The sign-up answer holds the new user's id either at the top or inside "user". */
    private static String idFromSignUp(JsonObject o) {
        if (o == null) return null;
        if (o.has("user") && o.get("user").isJsonObject()) {
            JsonObject u = o.getAsJsonObject("user");
            if (u.has("id") && !u.get("id").isJsonNull()) return u.get("id").getAsString();
        }
        if (o.has("id") && !o.get("id").isJsonNull()) return o.get("id").getAsString();
        return null;
    }

    /** Call on app start: re-checks the saved user is still active and has the same role. */
    public void refreshProfile(ApiCallback<Models.Profile> cb) {
        String uid = session.getUserId();
        if (uid == null) {
            cb.onError("Please log in.", 401);
            return;
        }
        loadProfile(uid, cb);
    }

    private void loadProfile(String userId, final ApiCallback<Models.Profile> cb) {
        ApiClient.run(api.getProfiles(q("select", "*", "id", "eq." + userId)),
                new ApiCallback<List<Models.Profile>>() {
                    @Override
                    public void onSuccess(List<Models.Profile> list) {
                        if (list == null || list.isEmpty()) {
                            session.clear();
                            cb.onError("No profile found for this account. Ask your store manager.", 404);
                            return;
                        }
                        Models.Profile p = list.get(0);
                        if (!p.isActive) {
                            session.clear();
                            cb.onError("This account is deactivated. Ask your store manager.", 403);
                            return;
                        }
                        session.saveProfile(p);
                        cb.onSuccess(p);
                    }

                    @Override
                    public void onError(String message, int status) {
                        if (status == 401) session.clear();
                        cb.onError(message, status);
                    }
                });
    }

    /** Logs out immediately (the server is told in the background). */
    public void logout() {
        String token = session.getAccessToken();
        session.clear();
        if (token != null) {
            api.logout("Bearer " + token).enqueue(new Callback<ResponseBody>() {
                @Override public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) { }
                @Override public void onFailure(Call<ResponseBody> call, Throwable t) { }
            });
        }
    }

    public void changePassword(String newPassword, ApiCallback<Void> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("password", newPassword);
        ApiClient.run(api.updateUser(b), map(cb, (ResponseBody rb) -> (Void) null));
    }

    // =====================================================================
    // STORE SETTINGS  (name / branch / address / SC-PWD discount rate)
    // =====================================================================

    public void getSettings(ApiCallback<Models.StoreSettings> cb) {
        ApiClient.run(api.getSettings(q("select", "*")),
                map(cb, (List<Models.Setting> l) -> Models.StoreSettings.from(l)));
    }

    /** Admin only. rate is 0.20 for 20%. */
    public void updateDiscountRate(double rate, ApiCallback<Boolean> cb) {
        updateSetting("sc_pwd_discount_rate", String.format(Locale.US, "%.2f", rate), cb);
    }

    /** Admin only. Keys: store_name, store_branch, store_address, sc_pwd_discount_rate. */
    public void updateSetting(String key, String value, ApiCallback<Boolean> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("value", value);
        ApiClient.run(api.updateSetting(q("key", "eq." + key), b),
                map(cb, (List<Models.Setting> l) -> l != null && !l.isEmpty()));
    }

    // =====================================================================
    // CATEGORIES
    // =====================================================================

    public void listCategories(ApiCallback<List<Models.Category>> cb) {
        ApiClient.run(api.getCategories(q("select", "*", "order", "category_name.asc")), cb);
    }

    /** Admin only. */
    public void addCategory(String name, ApiCallback<Models.Category> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("category_name", name == null ? "" : name.trim());
        ApiClient.run(api.addCategory(b),
                map(cb, (List<Models.Category> l) -> (l == null || l.isEmpty()) ? null : l.get(0)));
    }

    /** Admin only. Renames a category. */
    public void renameCategory(long categoryId, String newName, ApiCallback<Boolean> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("category_name", newName == null ? "" : newName.trim());
        ApiClient.run(api.updateCategories(q("id", "eq." + categoryId), b),
                map(cb, (List<Models.Category> l) -> l != null && !l.isEmpty()));
    }

    /** Admin only. Products in that category become "Uncategorized". */
    public void deleteCategory(long categoryId, ApiCallback<Boolean> cb) {
        ApiClient.run(api.deleteCategories(q("id", "eq." + categoryId)),
                map(cb, (List<Models.Category> l) -> l != null && !l.isEmpty()));
    }

    // =====================================================================
    // PRODUCTS
    // =====================================================================

    /**
     * Product list. search = text typed in the search bar (name or barcode), may be null.
     * categoryId = selected chip (null = All). Employees get cost() == null automatically.
     */
    public void listProducts(String search, Long categoryId, ApiCallback<List<Models.Product>> cb) {
        Map<String, String> query = q("select", PRODUCT_SELECT, "order", "name.asc");
        if (categoryId != null) query.put("category_id", "eq." + categoryId);
        String s = clean(search);
        if (!s.isEmpty()) query.put("or", "(name.ilike.*" + s + "*,barcode.ilike.*" + s + "*)");
        ApiClient.run(api.getProducts(query), cb);
    }

    /** Barcode scan / price check. Delivers null if no product has that barcode. */
    public void findByBarcode(String barcode, ApiCallback<Models.Product> cb) {
        ApiClient.run(api.getProducts(q("select", PRODUCT_SELECT, "barcode", "eq." + clean(barcode), "limit", "1")),
                map(cb, (List<Models.Product> l) -> (l == null || l.isEmpty()) ? null : l.get(0)));
    }

    /**
     * Admin only. id == null -> add a new product, otherwise edit that product.
     * Also saves the cost price. Delivers the product id.
     */
    public void saveProduct(Long id, String barcode, String name, Long categoryId,
                            double price, double cost, int stockQty, int reorderLevel,
                            ApiCallback<Long> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_id", id);
        b.addProperty("p_barcode", barcode);
        b.addProperty("p_name", name);
        b.addProperty("p_category_id", categoryId);
        b.addProperty("p_price", Models.round2(price));
        b.addProperty("p_cost", Models.round2(cost));
        b.addProperty("p_stock_qty", stockQty);
        b.addProperty("p_reorder_level", reorderLevel);
        ApiClient.run(api.saveProduct(b), cb);
    }

    /** Admin only. */
    public void deleteProduct(long productId, ApiCallback<Boolean> cb) {
        ApiClient.run(api.deleteProducts(q("id", "eq." + productId)),
                map(cb, (List<Models.Product> l) -> l != null && !l.isEmpty()));
    }

    /** Admin only. Uploads a JPEG and saves its link on the product. Delivers the photo URL. */
    public void uploadProductImage(final long productId, byte[] jpegBytes, final ApiCallback<String> cb) {
        final String file = "p" + productId + ".jpg";
        RequestBody body = RequestBody.create(jpegBytes, MediaType.get("image/jpeg"));

        ApiClient.run(api.uploadProductImage(file, body), new ApiCallback<ResponseBody>() {
            @Override
            public void onSuccess(ResponseBody ignored) {
                final String url = SupabaseConfig.SUPABASE_URL + "/storage/v1/object/public/"
                        + SupabaseConfig.IMAGE_BUCKET + "/" + file + "?v=" + System.currentTimeMillis();
                JsonObject b = new JsonObject();
                b.addProperty("image_url", url);
                ApiClient.run(api.patchProducts(q("id", "eq." + productId), b),
                        map(cb, (List<Models.Product> l) -> url));
            }

            @Override
            public void onError(String message, int status) { cb.onError(message, status); }
        });
    }

    // =====================================================================
    // SALES / CHECKOUT
    // =====================================================================

    /** Same math as the database, for the live totals on the cart + payment screens. */
    public static Models.Totals computeTotals(List<Models.CartItem> cart, boolean scPwd, double scPwdRate) {
        double total = 0;
        for (Models.CartItem c : cart) total += c.lineTotal();
        total = Models.round2(total);
        double vatable = Models.round2(total / 1.12);

        Models.Totals t = new Models.Totals();
        t.total = total;
        t.vatable = vatable;
        if (scPwd) {
            t.vat = 0;
            t.discount = Models.round2(vatable * scPwdRate);
            t.due = Models.round2(vatable - t.discount);
        } else {
            t.vat = Models.round2(total - vatable);
            t.discount = 0;
            t.due = total;
        }
        return t;
    }

    /** Preview of the next receipt number for the "New sale" header (the real one comes from createSale). */
    public void nextTransactionNo(ApiCallback<String> cb) {
        ApiClient.run(api.nextTransactionNo(new JsonObject()), cb);
    }

    /**
     * Save the sale (ONE all-or-nothing step on the server: stock check, stock deduction,
     * totals, receipt number). Delivers the saved Transaction - show THIS on the receipt.
     *
     * paymentMethod: "Cash" | "E-wallet" | "Card"
     * amountPaid:    cash handed over (ignored for E-wallet / Card)
     * scPwdIdNumber: null/empty = no discount; otherwise the Senior/PWD ID number
     */
    public void createSale(List<Models.CartItem> cart, String paymentMethod, double amountPaid,
                           String scPwdIdNumber, ApiCallback<Models.Transaction> cb) {
        Map<Long, Integer> merged = new LinkedHashMap<>();       // same product twice -> one line
        for (Models.CartItem c : cart) {
            Integer cur = merged.get(c.product.id);
            merged.put(c.product.id, (cur == null ? 0 : cur) + c.qty);
        }
        JsonArray items = new JsonArray();
        for (Map.Entry<Long, Integer> e : merged.entrySet()) {
            JsonObject o = new JsonObject();
            o.addProperty("product_id", e.getKey());
            o.addProperty("quantity", e.getValue());
            items.add(o);
        }

        String idNo = (scPwdIdNumber == null || scPwdIdNumber.trim().isEmpty()) ? null : scPwdIdNumber.trim();

        JsonObject b = new JsonObject();
        b.add("p_items", items);
        b.addProperty("p_payment_method", paymentMethod);
        b.addProperty("p_amount_paid", Models.round2(amountPaid));
        b.addProperty("p_discount_id_number", idNo);
        ApiClient.run(api.createSale(b), cb);
    }

    // =====================================================================
    // TRANSACTION HISTORY
    // =====================================================================

    /**
     * Employees automatically get ONLY their own sales; Admins get everyone's.
     *
     * from / toExclusive: store-local dates, e.g. Today = (today, today+1),
     *                     Yesterday = (today-1, today), This week = (monday, monday+7).
     *                     Pass null for both to ignore dates.
     * txnNoSearch:        text typed in "Search transaction no." (may be null)
     */
    public void listTransactions(LocalDate from, LocalDate toExclusive, String txnNoSearch,
                                 ApiCallback<List<Models.Transaction>> cb) {
        Map<String, String> query = q("select", TXN_SELECT, "order", "created_at.desc", "limit", "300");
        if (from != null && toExclusive != null) {
            query.put("and", "(created_at.gte." + Fmt.startOfDayUtc(from)
                    + ",created_at.lt." + Fmt.startOfDayUtc(toExclusive) + ")");
        }
        String s = clean(txnNoSearch);
        if (!s.isEmpty()) query.put("transaction_no", "ilike.*" + s + "*");
        ApiClient.run(api.getTransactions(query), cb);
    }

    /** One receipt with its items (to re-open an old receipt). */
    public void getTransaction(String transactionNo, ApiCallback<Models.Transaction> cb) {
        ApiClient.run(api.getTransactions(q("select", TXN_SELECT, "transaction_no", "eq." + clean(transactionNo), "limit", "1")),
                map(cb, (List<Models.Transaction> l) -> (l == null || l.isEmpty()) ? null : l.get(0)));
    }

    /** Admin only. Marks the sale Voided and puts the items back in stock. */
    public void voidTransaction(String transactionNo, ApiCallback<Void> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_transaction_no", transactionNo);
        ApiClient.run(api.voidTransaction(b), map(cb, (ResponseBody rb) -> (Void) null));
    }

    // =====================================================================
    // INVENTORY
    // =====================================================================

    /** Items at or below their reorder level (also gives the red badge / bell count = list.size()). */
    public void listLowStock(ApiCallback<List<Models.LowStockItem>> cb) {
        ApiClient.run(api.getLowStock(q("select", "*")), cb);
    }

    /** Delivery received. deliveryRef is the optional "DR-10294" text. Delivers the new stock level. */
    public void stockIn(long productId, int quantity, String deliveryRef, ApiCallback<Integer> cb) {
        recordStockMovement(productId, Math.abs(quantity), "Stock-in", deliveryRef, cb);
    }

    /**
     * Adjustment tab. reason: "Damaged" | "Expired" | "Count Correction".
     * For Damaged/Expired pass the quantity as a positive number - it is removed automatically.
     * For Count Correction pass a signed number (+3 adds, -3 removes).
     */
    public void adjustStock(long productId, int quantity, String reason, String note, ApiCallback<Integer> cb) {
        int change = ("Damaged".equals(reason) || "Expired".equals(reason)) ? -Math.abs(quantity) : quantity;
        recordStockMovement(productId, change, reason, note, cb);
    }

    /** Low-level version: change is signed (+ adds stock, - removes). */
    public void recordStockMovement(long productId, int change, String reason, String note, ApiCallback<Integer> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_product_id", productId);
        b.addProperty("p_change", change);
        b.addProperty("p_reason", reason);
        b.addProperty("p_note", (note == null || note.trim().isEmpty()) ? null : note.trim());
        ApiClient.run(api.recordStockMovement(b), cb);
    }

    /** "Recent movements" / History tab. */
    public void listInventoryLogs(int limit, ApiCallback<List<Models.InventoryLog>> cb) {
        ApiClient.run(api.getInventoryLogs(q("select", "*", "order", "created_at.desc", "limit", String.valueOf(limit))), cb);
    }

    // =====================================================================
    // REPORTS      period: "day" | "week" | "month"
    // =====================================================================

    /** Simple numbers. For an Employee this is "MY SALES TODAY" (own sales only). */
    public void salesReport(String period, ApiCallback<Models.SalesReport> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_period", period);
        ApiClient.run(api.salesReport(b), cb);
    }

    /** Admin Home + Reports screens (totals, vs-last-period, by hour/day/category/employee, best sellers). */
    public void adminReport(String period, ApiCallback<Models.AdminReport> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_period", period);
        ApiClient.run(api.adminReport(b), cb);
    }

    // =====================================================================
    // USER ACCOUNTS (Admin only; new accounts are created in the Supabase dashboard)
    // =====================================================================

    public void listUsers(ApiCallback<List<Models.Profile>> cb) {
        ApiClient.run(api.getProfiles(q("select", "*", "order", "full_name.asc")), cb);
    }

    /** role: "admin" | "employee". You cannot change your own role. */
    public void setUserRole(String userId, String role, ApiCallback<Models.Profile> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("role", role);
        patchProfile(userId, b, cb);
    }

    /** Switch an account on/off. You cannot deactivate yourself. */
    public void setUserActive(String userId, boolean active, ApiCallback<Models.Profile> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("is_active", active);
        patchProfile(userId, b, cb);
    }

    private void patchProfile(String userId, JsonObject body, ApiCallback<Models.Profile> cb) {
        ApiClient.run(api.updateProfiles(q("id", "eq." + userId), body), new ApiCallback<List<Models.Profile>>() {
            @Override
            public void onSuccess(List<Models.Profile> list) {
                if (list == null || list.isEmpty()) cb.onError("You are not allowed to do that.", 403);
                else cb.onSuccess(list.get(0));
            }

            @Override
            public void onError(String message, int status) { cb.onError(message, status); }
        });
    }
}