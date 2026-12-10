package com.autolendio.autolendio_analytics.application.email;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The only way a number reaches an email — subjects and preheaders included. Every unit is
 * glued to its value with a no-break space (U+00A0) so a phone can never wrap "23 900 €" into
 * "23" / "900 €"; the thousands separator is a no-break space for the same reason (it used to
 * be a plain ASCII space despite a comment claiming otherwise).
 */
public final class EmailFormat {

    public static final char NBSP = '\u00A0';
    /** {@link #NBSP} as a String. Concatenate with this, never the char: {@code 25 + NBSP} is int arithmetic (185). */
    private static final String NB = String.valueOf(NBSP);
    static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private EmailFormat() {
    }

    private static final java.util.Map<String, String> MAKE_OVERRIDES = java.util.Map.of(
            "bmw", "BMW", "vw", "VW", "mg", "MG", "ds", "DS", "gmc", "GMC", "byd", "BYD", "mini", "MINI");

    /**
     * Makes arrive lowercase from the catalog ("bmw", "mercedes-benz"); this writes them as the brands do.
     * Mirrors login-anchor's {@code formatMake}, so an email and the dashboard name a car the same way.
     */
    public static String make(String make) {
        String key = make.trim().toLowerCase(Locale.ROOT);
        if (MAKE_OVERRIDES.containsKey(key)) {
            return MAKE_OVERRIDES.get(key);
        }
        if (!make.equals(key)) {
            return make;
        }
        StringBuilder out = new StringBuilder(key.length());
        boolean start = true;
        for (char c : key.toCharArray()) {
            out.append(start ? Character.toUpperCase(c) : c);
            start = c == ' ' || c == '-';
        }
        return out.toString();
    }

    public static String number(long value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(NBSP);
        return new DecimalFormat("#,##0", symbols).format(value);
    }

    public static String eur(BigDecimal value) {
        return eur(value.longValue());
    }

    public static String eur(long value) {
        return number(value) + NB + "€";
    }

    /** Low-certainty prices are rounded to 500 so the email never shows precision the data lacks. */
    public static String eurApprox(BigDecimal value) {
        long rounded = Math.round(value.doubleValue() / 500d) * 500;
        return "~" + eur(rounded);
    }

    public static String km(long value) {
        return number(value) + NB + "км";
    }

    public static String days(int value) {
        return value + NB + (value == 1 ? "ден" : "дни");
    }

    public static String ps(int value) {
        return value + NB + "к.с.";
    }

    public static String year(int value) {
        return value + NB + "г.";
    }

    public static String date(Instant instant) {
        return DATE.format(instant.atZone(SOFIA)) + NB + "г.";
    }

    public static String time(Instant instant) {
        return TIME.format(instant.atZone(SOFIA));
    }

    public static String percent(int value) {
        return value + "%";
    }

    /** Signed percent with a real minus sign, for price gaps: "+10%", "−12%". */
    public static String signedPercent(int value) {
        return (value > 0 ? "+" : value < 0 ? "−" : "") + Math.abs(value) + "%";
    }
}
