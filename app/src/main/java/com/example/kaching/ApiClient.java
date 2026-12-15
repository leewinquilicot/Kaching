package com.example.kaching;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLException;

import okhttp3.Authenticator;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.Route;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * this si ApiClient.java, Builds the one shared Retrofit client:
 *  - adds the apikey + the logged-in user's token to every request
 *  - silently refreshes an expired token and retries once
 *  - turns server errors into short, readable messages
 */
public final class ApiClient {

    private static volatile ApiClient instance;

    public static ApiClient get(Context context) {
        if (instance == null) {
            synchronized (ApiClient.class) {
                if (instance == null) instance = new ApiClient(context.getApplicationContext());
            }
        }
        return instance;
    }

    private final SessionManager session;
    private final SupabaseApi api;
    private final Gson gson = new GsonBuilder().serializeNulls().create();   // nulls must be sent (e.g. p_id = null)
    private final Object refreshLock = new Object();

    public SupabaseApi api()           { return api; }
    public SessionManager session()    { return session; }

    private ApiClient(Context context) {
        final SessionManager s = new SessionManager(context);
        this.session = s;

        final String baseUrl = SupabaseConfig.SUPABASE_URL.endsWith("/")
                ? SupabaseConfig.SUPABASE_URL : SupabaseConfig.SUPABASE_URL + "/";

        final OkHttpClient plain = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();

        // ---- adds apikey + Authorization to every request ----
        Interceptor headers = new Interceptor() {
            @Override
            public Response intercept(Chain chain) throws IOException {
                Request orig = chain.request();
                Request.Builder b = orig.newBuilder()
                        .header("apikey", SupabaseConfig.SUPABASE_KEY)
                        .header("Accept", "application/json");
                String path = orig.url().encodedPath();
                boolean isLogin = path.endsWith("/auth/v1/token") || path.endsWith("/auth/v1/signup");
                String token = s.getAccessToken();
                if (!isLogin && token != null && orig.header("Authorization") == null) {
                    b.header("Authorization", "Bearer " + token);
                }
                return chain.proceed(b.build());
            }
        };

        // ---- on 401 (expired token): refresh once, then retry ----
        Authenticator authenticator = new Authenticator() {
            @Override
            public Request authenticate(Route route, Response response) throws IOException {
                if (response.request().url().encodedPath().contains("/auth/v1/token")) return null; // login/refresh itself failed
                String sent = response.request().header("Authorization");
                if (sent == null) return null;
                if (priorCount(response) >= 2) return null;

                synchronized (refreshLock) {
                    String current = s.getAccessToken();
                    // another request already refreshed the token -> just retry with the new one
                    if (current != null && !sent.equals("Bearer " + current)) {
                        return response.request().newBuilder().header("Authorization", "Bearer " + current).build();
                    }
                    String refresh = s.getRefreshToken();
                    if (refresh == null) return null;

                    JsonObject body = new JsonObject();
                    body.addProperty("refresh_token", refresh);
                    Request req = new Request.Builder()
                            .url(baseUrl + "auth/v1/token?grant_type=refresh_token")
                            .header("apikey", SupabaseConfig.SUPABASE_KEY)
                            .post(RequestBody.create(body.toString(), MediaType.get("application/json")))
                            .build();

                    try (Response r = plain.newCall(req).execute()) {
                        if (r.isSuccessful() && r.body() != null) {
                            Models.AuthResponse a = gson.fromJson(r.body().string(), Models.AuthResponse.class);
                            if (a != null && a.accessToken != null) {
                                s.saveTokens(a.accessToken, a.refreshToken);
                                return response.request().newBuilder()
                                        .header("Authorization", "Bearer " + a.accessToken).build();
                            }
                        }
                    }
                    s.clear();   // refresh token is no good -> user must log in again
                    return null;
                }
            }
        };

        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(headers)
                .authenticator(authenticator)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();

        this.api = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(SupabaseApi.class);
    }

    private static int priorCount(Response r) {
        int c = 1;
        while ((r = r.priorResponse()) != null) c++;
        return c;
    }

    // ------------------------------------------------------------------
    // Run any Retrofit call and deliver the result to an ApiCallback
    // ------------------------------------------------------------------
    public static <T> void run(Call<T> call, final ApiCallback<T> cb) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> c, retrofit2.Response<T> r) {
                if (r.isSuccessful()) {
                    cb.onSuccess(r.body());
                } else {
                    cb.onError(readError(r), r.code());
                }
            }

            @Override
            public void onFailure(Call<T> c, Throwable t) {
                boolean network = t instanceof UnknownHostException || t instanceof SocketTimeoutException
                        || t instanceof ConnectException || t instanceof SSLException;
                cb.onError(network
                        ? "No internet connection. Please try again."
                        : "Something went wrong: " + t.getMessage(), -1);
            }
        });
    }

    /** Turns the server's error JSON into one short sentence for the user. */
    static String readError(retrofit2.Response<?> r) {
        int code = r.code();
        String raw = "";
        try {
            if (r.errorBody() != null) raw = r.errorBody().string();
        } catch (IOException ignored) { }

        String msg = null;
        try {
            JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
            for (String k : new String[]{"message", "msg", "error_description", "error"}) {
                if (o.has(k) && !o.get(k).isJsonNull()) {
                    msg = o.get(k).getAsString();
                    break;
                }
            }
        } catch (Exception ignored) { }

        String lower = msg == null ? "" : msg.toLowerCase(Locale.ROOT);
        if (code == 401) return "Session expired. Please log in again.";
        if (lower.contains("row-level security") || lower.contains("permission denied")) {
            return "You are not allowed to do that.";
        }
        if (lower.contains("products_barcode_key")) return "That barcode is already used by another product.";
        if (lower.contains("categories_name_unique")) return "That category already exists.";
        if (lower.contains("violates foreign key")) return "This item is still being used elsewhere.";
        if (msg != null && !msg.isEmpty()) return msg;
        return "Request failed (" + code + "). Please try again.";
    }
}