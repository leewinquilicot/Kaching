package com.example.kaching;

import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Headers;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.QueryMap;

public interface SupabaseApi {

    // ================================================================== AUTH
    @POST("auth/v1/token")
    Call<Models.AuthResponse> signIn(@Query("grant_type") String grantType, @Body JsonObject body);

    @POST("auth/v1/signup")
    Call<JsonObject> signUp(@Body JsonObject body);

    @POST("rest/v1/rpc/activate_account")
    Call<ResponseBody> activateAccount(@Body JsonObject body);

    @PUT("auth/v1/user")
    Call<ResponseBody> updateUser(@Body JsonObject body);

    @POST("auth/v1/logout")
    Call<ResponseBody> logout(@Header("Authorization") String bearer);

    // ============================================================== PROFILES
    @GET("rest/v1/profiles")
    Call<List<Models.Profile>> getProfiles(@QueryMap Map<String, String> query);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/profiles")
    Call<List<Models.Profile>> updateProfiles(@QueryMap Map<String, String> query, @Body JsonObject body);

    // ============================================================ CATEGORIES
    @GET("rest/v1/categories")
    Call<List<Models.Category>> getCategories(@QueryMap Map<String, String> query);

    @Headers("Prefer: return=representation")
    @POST("rest/v1/categories")
    Call<List<Models.Category>> addCategory(@Body JsonObject body);

    @Headers("Prefer: return=representation")
    @DELETE("rest/v1/categories")
    Call<List<Models.Category>> deleteCategories(@QueryMap Map<String, String> query);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/categories")
    Call<List<Models.Category>> updateCategories(@QueryMap Map<String, String> query, @Body JsonObject body);

    // ============================================================== PRODUCTS
    @GET("rest/v1/products")
    Call<List<Models.Product>> getProducts(@QueryMap Map<String, String> query);

    @POST("rest/v1/rpc/save_product")
    Call<Long> saveProduct(@Body JsonObject body);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/products")
    Call<List<Models.Product>> patchProducts(@QueryMap Map<String, String> query, @Body JsonObject body);

    @Headers("Prefer: return=representation")
    @DELETE("rest/v1/products")
    Call<List<Models.Product>> deleteProducts(@QueryMap Map<String, String> query);

    // ================================================================= SALES
    @POST("rest/v1/rpc/create_sale")
    Call<Models.Transaction> createSale(@Body JsonObject body);

    @POST("rest/v1/rpc/next_transaction_no")
    Call<String> nextTransactionNo(@Body JsonObject emptyBody);

    @POST("rest/v1/rpc/void_transaction")
    Call<ResponseBody> voidTransaction(@Body JsonObject body);

    @GET("rest/v1/transactions")
    Call<List<Models.Transaction>> getTransactions(@QueryMap Map<String, String> query);

    @POST("rest/v1/rpc/export_my_sales")
    Call<List<Models.Transaction>> exportMySales(@Body JsonObject body);

    // ============================================================= INVENTORY
    @GET("rest/v1/low_stock_products")
    Call<List<Models.LowStockItem>> getLowStock(@QueryMap Map<String, String> query);

    @POST("rest/v1/rpc/record_stock_movement")
    Call<Integer> recordStockMovement(@Body JsonObject body);

    @GET("rest/v1/inventory_logs")
    Call<List<Models.InventoryLog>> getInventoryLogs(@QueryMap Map<String, String> query);

    // ========================================================= NOTIFICATIONS
    @POST("rest/v1/rpc/get_notifications")
    Call<List<Models.NotificationItem>> getNotifications(@Body JsonObject emptyBody);

    // =============================================================== REPORTS
    @POST("rest/v1/rpc/sales_report")
    Call<Models.SalesReport> salesReport(@Body JsonObject body);

    @POST("rest/v1/rpc/admin_report")
    Call<Models.AdminReport> adminReport(@Body JsonObject body);

    // ============================================================== SETTINGS
    @GET("rest/v1/settings")
    Call<List<Models.Setting>> getSettings(@QueryMap Map<String, String> query);

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/settings")
    Call<List<Models.Setting>> updateSetting(@QueryMap Map<String, String> query, @Body JsonObject body);

    // ============================================================== STORAGE
    @Headers("x-upsert: true")
    @POST("storage/v1/object/product-images/{file}")
    Call<ResponseBody> uploadProductImage(@Path("file") String file, @Body RequestBody image);
}