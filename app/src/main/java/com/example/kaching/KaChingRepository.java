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

    /** Normalizes a role string to exactly "admin" or "employee". */
    private static String normalizeRole(String role) {
        if (role == null) return "employee";
        String r = role.trim().toLowerCase(Locale.ROOT);
        return "admin".equals(r) ? "admin" : "employee";
    }

    // =====================================================================
    // AUTH
    // =====================================================================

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
                    cb.onError(message, status);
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

    /** Backwards-compatible overload: creates the login with role = "employee". */
    public void signUp(String fullName, String email, String password, ApiCallback<JsonObject> cb) {
        signUp(fullName, email, password, "employee", cb);
    }

    /**
     * Creates a login in Supabase Auth. The "role" is sent in the signup metadata so the
     * handle_new_user() trigger creates the profile row with the correct role immediately.
     * activate_account() then flips is_active = true.
     */
    public void signUp(String fullName, String email, String password, String role, ApiCallback<JsonObject> cb) {
        JsonObject data = new JsonObject();
        data.addProperty("full_name", fullName == null ? "" : fullName.trim());
        data.addProperty("role", normalizeRole(role));
        JsonObject b = new JsonObject();
        b.addProperty("email", email == null ? "" : email.trim());
        b.addProperty("password", password == null ? "" : password);
        b.add("data", data);
        ApiClient.run(api.signUp(b), cb);
    }

    /**
     * Admin only: creates a new Employee / Admin account in one step.
     *
     * IMPORTANT: Supabase's /auth/v1/signup replaces the caller's session with the new user's
     * session. If we don't restore the admin's tokens afterwards, the follow-up RPC call to
     * activate_account() would run as the new (non-admin) user and fail with
     * "Only an admin can create accounts".
     *
     * So we:
     *   1. Save the admin's tokens + profile
     *   2. Clear the session (signup then goes out with the anon key)
     *   3. Sign up
     *   4. Restore the admin's tokens + profile
     *   5. Call activate_account() as the admin
     */
    public void createAccount(final String fullName, String email, String password, final String role,
                              final ApiCallback<Boolean> cb) {
        final String safeRole = normalizeRole(role);

        // 1. Save admin's current session
        final String savedAccess  = session.getAccessToken();
        final String savedRefresh = session.getRefreshToken();
        final String savedUserId  = session.getUserId();
        final String savedName    = session.getFullName();
        final String savedEmail   = session.getEmail();
        final String savedRole    = session.getRole();

        // 2. Clear session so signup does not inherit the admin's bearer token
        session.clear();

        // 3. Sign up the new user
        signUp(fullName, email, password, safeRole, new ApiCallback<JsonObject>() {
            @Override
            public void onSuccess(JsonObject answer) {
                // 4. Restore admin session BEFORE activating
                restoreAdminSession(savedAccess, savedRefresh, savedUserId, savedName, savedEmail, savedRole);

                final String userId = idFromSignUp(answer);
                final boolean canLoginNow = answer != null && answer.has("access_token");
                if (userId == null) {
                    cb.onError("The account could not be created. Please try again.", -1);
                    return;
                }

                // 5. Activate as admin
                JsonObject b = new JsonObject();
                b.addProperty("p_user_id", userId);
                b.addProperty("p_full_name", fullName == null ? "" : fullName.trim());
                b.addProperty("p_role", safeRole);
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
                // Restore admin session even if signup failed
                restoreAdminSession(savedAccess, savedRefresh, savedUserId, savedName, savedEmail, savedRole);
                cb.onError(message, status);
            }
        });
    }

    /** Restores the admin's tokens and profile after a signup may have overwritten them. */
    private void restoreAdminSession(String access, String refresh, String userId,
                                     String fullName, String email, String role) {
        if (access == null) return;
        session.saveTokens(access, refresh);
        if (userId != null) {
            Models.Profile p = new Models.Profile();
            p.id = userId;
            p.fullName = fullName == null ? "" : fullName;
            p.email = email == null ? "" : email;
            p.role = role == null ? "admin" : role;
            p.isActive = true;
            session.saveProfile(p);
        }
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
    // STORE SETTINGS
    // =====================================================================

    public void getSettings(ApiCallback<Models.StoreSettings> cb) {
        ApiClient.run(api.getSettings(q("select", "*")),
                map(cb, (List<Models.Setting> l) -> Models.StoreSettings.from(l)));
    }

    public void updateDiscountRate(double rate, ApiCallback<Boolean> cb) {
        updateSetting("sc_pwd_discount_rate", String.format(Locale.US, "%.2f", rate), cb);
    }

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

    public void addCategory(String name, ApiCallback<Models.Category> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("category_name", name == null ? "" : name.trim());
        ApiClient.run(api.addCategory(b),
                map(cb, (List<Models.Category> l) -> (l == null || l.isEmpty()) ? null : l.get(0)));
    }

    public void renameCategory(long categoryId, String newName, ApiCallback<Boolean> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("category_name", newName == null ? "" : newName.trim());
        ApiClient.run(api.updateCategories(q("id", "eq." + categoryId), b),
                map(cb, (List<Models.Category> l) -> l != null && !l.isEmpty()));
    }

    public void deleteCategory(long categoryId, ApiCallback<Boolean> cb) {
        ApiClient.run(api.deleteCategories(q("id", "eq." + categoryId)),
                map(cb, (List<Models.Category> l) -> l != null && !l.isEmpty()));
    }

    // =====================================================================
    // PRODUCTS
    // =====================================================================

    public void listProducts(String search, Long categoryId, ApiCallback<List<Models.Product>> cb) {
        Map<String, String> query = q("select", PRODUCT_SELECT, "order", "name.asc");
        if (categoryId != null) query.put("category_id", "eq." + categoryId);
        String s = clean(search);
        if (!s.isEmpty()) query.put("or", "(name.ilike.*" + s + "*,barcode.ilike.*" + s + "*)");
        ApiClient.run(api.getProducts(query), cb);
    }

    public void findByBarcode(String barcode, ApiCallback<Models.Product> cb) {
        ApiClient.run(api.getProducts(q("select", PRODUCT_SELECT, "barcode", "eq." + clean(barcode), "limit", "1")),
                map(cb, (List<Models.Product> l) -> (l == null || l.isEmpty()) ? null : l.get(0)));
    }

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

    public void deleteProduct(long productId, ApiCallback<Boolean> cb) {
        ApiClient.run(api.deleteProducts(q("id", "eq." + productId)),
                map(cb, (List<Models.Product> l) -> l != null && !l.isEmpty()));
    }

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

    public void nextTransactionNo(ApiCallback<String> cb) {
        ApiClient.run(api.nextTransactionNo(new JsonObject()), cb);
    }

    public void createSale(List<Models.CartItem> cart, String paymentMethod, double amountPaid,
                           String scPwdIdNumber, ApiCallback<Models.Transaction> cb) {
        Map<Long, Integer> merged = new LinkedHashMap<>();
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

    public void getTransaction(String transactionNo, ApiCallback<Models.Transaction> cb) {
        ApiClient.run(api.getTransactions(q("select", TXN_SELECT, "transaction_no", "eq." + clean(transactionNo), "limit", "1")),
                map(cb, (List<Models.Transaction> l) -> (l == null || l.isEmpty()) ? null : l.get(0)));
    }

    public void voidTransaction(String transactionNo, ApiCallback<Void> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_transaction_no", transactionNo);
        ApiClient.run(api.voidTransaction(b), map(cb, (ResponseBody rb) -> (Void) null));
    }

    // =====================================================================
    // INVENTORY
    // =====================================================================

    public void listLowStock(ApiCallback<List<Models.LowStockItem>> cb) {
        ApiClient.run(api.getLowStock(q("select", "*")), cb);
    }

    public void stockIn(long productId, int quantity, String deliveryRef, ApiCallback<Integer> cb) {
        recordStockMovement(productId, Math.abs(quantity), "Stock-in", deliveryRef, cb);
    }

    public void adjustStock(long productId, int quantity, String reason, String note, ApiCallback<Integer> cb) {
        int change = ("Damaged".equals(reason) || "Expired".equals(reason)) ? -Math.abs(quantity) : quantity;
        recordStockMovement(productId, change, reason, note, cb);
    }

    public void recordStockMovement(long productId, int change, String reason, String note, ApiCallback<Integer> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_product_id", productId);
        b.addProperty("p_change", change);
        b.addProperty("p_reason", reason);
        b.addProperty("p_note", (note == null || note.trim().isEmpty()) ? null : note.trim());
        ApiClient.run(api.recordStockMovement(b), cb);
    }

    public void listInventoryLogs(int limit, ApiCallback<List<Models.InventoryLog>> cb) {
        ApiClient.run(api.getInventoryLogs(q("select", "*", "order", "created_at.desc", "limit", String.valueOf(limit))), cb);
    }

    // =====================================================================
    // REPORTS
    // =====================================================================

    public void salesReport(String period, ApiCallback<Models.SalesReport> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_period", period);
        ApiClient.run(api.salesReport(b), cb);
    }

    public void adminReport(String period, ApiCallback<Models.AdminReport> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("p_period", period);
        ApiClient.run(api.adminReport(b), cb);
    }

    // =====================================================================
    // USER ACCOUNTS
    // =====================================================================

    public void listUsers(ApiCallback<List<Models.Profile>> cb) {
        ApiClient.run(api.getProfiles(q("select", "*", "order", "full_name.asc")), cb);
    }

    public void setUserRole(String userId, String role, ApiCallback<Models.Profile> cb) {
        JsonObject b = new JsonObject();
        b.addProperty("role", role);
        patchProfile(userId, b, cb);
    }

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