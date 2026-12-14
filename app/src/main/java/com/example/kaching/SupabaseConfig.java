package com.example.kaching;   // <-- must match the package line of your MainActivity.java

public final class SupabaseConfig {
    private SupabaseConfig() {}

    /** Supabase dashboard -> Project Settings -> API -> Project URL (no trailing slash). */
    public static final String SUPABASE_URL = "https://crwvxdqttqkcpmywzkzu.supabase.co";

    /** The anon / publishable key ONLY. NEVER put the service_role / secret key in the app. */
    public static final String SUPABASE_KEY = "sb_publishable_7r_WoHpAZ24jn1YFBW5mnQ__oaDQgJO";

    public static final String STORE_TIMEZONE = "Asia/Manila";
    public static final String IMAGE_BUCKET   = "product-images";
}