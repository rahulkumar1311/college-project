package com.rahul.jodaan.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Helper methods for formatting dates and computing deadline urgency.
 */
public final class DateFormatter {

    private static final DateTimeFormatter DISPLAY_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private DateFormatter() {}

    public static String formatDisplay(String isoDate) {
        if (isoDate == null || isoDate.isBlank()) return "N/A";
        try {
            LocalDate date = LocalDate.parse(isoDate.trim().substring(0, 10));
            return date.format(DISPLAY_FMT);
        } catch (Exception e) {
            return isoDate;
        }
    }

    public static long daysUntil(String isoDate) {
        if (isoDate == null || isoDate.isBlank()) return Long.MAX_VALUE;
        try {
            LocalDate date = LocalDate.parse(isoDate.trim().substring(0, 10));
            return ChronoUnit.DAYS.between(LocalDate.now(), date);
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    public static String deadlineBadgeText(String isoDate) {
        long days = daysUntil(isoDate);
        if (days == Long.MAX_VALUE) return "No deadline";
        if (days < 0) return "Closed";
        if (days == 0) return "Today!";
        if (days == 1) return "1 day left";
        if (days <= 7) return days + " days left";
        return formatDisplay(isoDate);
    }
}
