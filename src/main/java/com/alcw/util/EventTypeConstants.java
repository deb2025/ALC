package com.alcw.util;

import java.util.List;
import java.util.Locale;

/**
 * Shared canonical list and validator for Event "Type of Event" values.
 */
public final class EventTypeConstants {

    public static final List<String> ALLOWED_EVENT_TYPES = List.of(
            "Workshop",
            "Webinar",
            "Seminar",
            "Moot Court",
            "Exhibition",
            "In Conversation With Session",
            "Podcast",
            "Others"
    );

    private EventTypeConstants() {
    }

    public static String normalizeAndValidate(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new IllegalArgumentException("type_of_event is required.");
        }
        String trimmed = rawValue.trim().replaceAll("\\s+", " ");
        for (String allowed : ALLOWED_EVENT_TYPES) {
            if (allowed.equalsIgnoreCase(trimmed)) {
                return allowed;
            }
        }
        throw new IllegalArgumentException(
                "Type of Event must be one of: " + String.join(", ", ALLOWED_EVENT_TYPES) + "."
        );
    }

    public static String normalizeForFilter(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return "Others";
        }
        String trimmed = rawValue.trim().replaceAll("\\s+", " ");
        for (String allowed : ALLOWED_EVENT_TYPES) {
            if (allowed.equalsIgnoreCase(trimmed)) {
                return allowed;
            }
        }
        return "Others";
    }

    public static boolean matchesFilter(String storedValue, String filterValue) {
        if (filterValue == null || filterValue.isBlank() || "all".equalsIgnoreCase(filterValue.trim())) {
            return true;
        }
        String canonicalFilter = normalizeAndValidate(filterValue);
        return normalizeForFilter(storedValue).toLowerCase(Locale.ROOT)
                .equals(canonicalFilter.toLowerCase(Locale.ROOT));
    }
}
