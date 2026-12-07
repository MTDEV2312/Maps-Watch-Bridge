package com.diagnostic.mapswatchbridge;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Sanitizes navigation text for the Redmi Watch 5 Active font and extracts
 * a maneuver key to suppress minor distance/ETA ticks.
 */
final class NavSanitizer {
    private static final Pattern NUMBER_AND_UNIT = Pattern.compile(
            "\\b\\d+(?:[.,:]\\d+)?\\s*(?:km|m|mi|ft|yd|min|hrs?|h|s)?\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    private NavSanitizer() {}

    static String sanitizeForWatch(CharSequence input) {
        if (input == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isSurrogate(c)) {
                continue;
            }
            if (c == '\u00A0' || c == '\u2007' || c == '\u202F' || c == '\n' || c == '\r' || c == '\t') {
                out.append(' ');
                continue;
            }
            switch (c) {
                case '\u2192':
                case '\u27A1':
                case '\u21B1':
                case '\u21B3':
                    out.append("->");
                    continue;
                case '\u2190':
                case '\u2B05':
                case '\u21B0':
                case '\u21B2':
                    out.append("<-");
                    continue;
                case '\u2191':
                case '\u2B06':
                    out.append('^');
                    continue;
                case '\u2193':
                case '\u2B07':
                    out.append('v');
                    continue;
                case '\u2022':
                case '\u00B7':
                case '\u25CF':
                    out.append('-');
                    continue;
                default:
                    break;
            }
            if ((c >= 0x20 && c <= 0x7E) || (c >= 0xA1 && c <= 0xFF)) {
                out.append(c);
            }
        }
        return MULTI_SPACE.matcher(out.toString()).replaceAll(" ").trim();
    }

    static String buildManeuverKey(String title, String text) {
        String combined = (title + " | " + text).toLowerCase(Locale.ROOT);
        String normalized = NUMBER_AND_UNIT.matcher(combined).replaceAll("#");
        return MULTI_SPACE.matcher(normalized).replaceAll(" ").trim();
    }
}
