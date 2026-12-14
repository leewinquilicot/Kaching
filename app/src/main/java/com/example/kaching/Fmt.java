package com.example.kaching;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Small helpers so every screen formats money and dates the same way. Needs Android 8.0+ (API 26). */
public final class Fmt {
    private Fmt() {}

    private static final ZoneId ZONE = ZoneId.of(SupabaseConfig.STORE_TIMEZONE);

    /** 3482.5 -> "₱3,482.50" */
    public static String peso(double v) {
        return "\u20B1" + String.format(Locale.US, "%,.2f", v);
    }

    /** 3482.5 -> "3,482.50" (no peso sign, for receipts) */
    public static String plain(double v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    /** Today's date in the store's time zone (use for the Today / Yesterday / This week filters). */
    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    /** Database timestamp -> store-local date/time. */
    public static ZonedDateTime parse(String iso) {
        return OffsetDateTime.parse(iso).atZoneSameInstant(ZONE);
    }

    /** "2:31 PM" */
    public static String time(String iso) {
        return parse(iso).format(DateTimeFormatter.ofPattern("h:mm a", Locale.US));
    }

    /** "Dec 1, 2026 2:31 PM" */
    public static String dateTime(String iso) {
        return parse(iso).format(DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US));
    }

    /** Midnight of a store-local date, as UTC text for database filters. */
    static String startOfDayUtc(LocalDate d) {
        return d.atStartOfDay(ZONE).toInstant().toString();
    }
}