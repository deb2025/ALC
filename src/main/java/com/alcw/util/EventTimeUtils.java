package com.alcw.util;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * Parses event times in 12-hour AM/PM or 24-hour formats into LocalTime while preserving existing storage.
 */
public final class EventTimeUtils {

    private static final List<DateTimeFormatter> SUPPORTED_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("H:mm", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("H:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.ENGLISH)
    );

    private EventTimeUtils() {
    }

    public static LocalTime parseFlexibleTime(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }
        String normalized = rawValue.trim()
                .replaceAll("\\s+", " ")
                .replaceAll("(?i)\\b([ap])\\.?m\\.?\\b", "$1M")
                .toUpperCase(Locale.ENGLISH);

        // Allow compact inputs like "2:30PM" by inserting a space before AM/PM
        normalized = normalized.replaceAll("(?<=\\d)(AM|PM)$", " $1");

        for (DateTimeFormatter formatter : SUPPORTED_FORMATTERS) {
            try {
                return LocalTime.parse(normalized, formatter);
            } catch (DateTimeParseException ignored) {
                // Try next accepted time pattern
            }
        }
        throw new IllegalArgumentException("Invalid time format. Use 12-hour AM/PM (e.g. 02:30 PM) or 24-hour HH:mm.");
    }
}
