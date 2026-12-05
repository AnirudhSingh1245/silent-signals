package com.silentsignals.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Converts epoch milliseconds from the database into readable text. */
public final class DateTimeUtil {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DateTimeUtil() {
    }

    public static String formatDateTime(long epochMillis) {
        return FORMATTER.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
    }

    /** Same as formatDateTime, but shows "-" when there is no value (for example, a workflow never run). */
    public static String formatOrDash(Long epochMillis) {
        return epochMillis == null ? "-" : formatDateTime(epochMillis);
    }
}
