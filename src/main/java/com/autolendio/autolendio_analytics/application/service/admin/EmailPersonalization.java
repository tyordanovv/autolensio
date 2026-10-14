package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.auth.User;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-recipient placeholders for admin emails: {@code {{firstName}}}, {@code {{lastName}}},
 * {@code {{fullName}}} and {@code {{email}}}, each with an optional fallback used when the value
 * is missing — {@code Здравейте, {{firstName|колега}}!}.
 *
 * <p>The stored email keeps the raw template (history shows what the admin wrote); substitution
 * happens per recipient at send time. Unknown placeholders are left untouched so a literal
 * {@code {{…}}} in a campaign is never silently eaten.
 */
final class EmailPersonalization {

    private static final Pattern TOKEN =
            Pattern.compile("\\{\\{\\s*(firstName|lastName|fullName|email)\\s*(?:\\|([^}]*))?}}");

    private EmailPersonalization() {
    }

    /** For an HTML body: substituted values are escaped. */
    static String html(String template, User user) {
        return apply(template, user, true);
    }

    /** For a subject line: plain text, nothing to escape. */
    static String text(String template, User user) {
        return apply(template, user, false);
    }

    private static String apply(String template, User user, boolean escape) {
        if (template == null || template.indexOf("{{") < 0) {
            return template;
        }
        Matcher m = TOKEN.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = valueOf(m.group(1), user);
            if (value == null || value.isBlank()) {
                value = m.group(2) != null ? m.group(2).trim() : "";
            }
            m.appendReplacement(out, Matcher.quoteReplacement(escape ? escapeHtml(value) : value));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String valueOf(String key, User user) {
        if (user == null) {
            return null;
        }
        return switch (key) {
            case "firstName" -> trim(user.getFirstName());
            case "lastName" -> trim(user.getLastName());
            case "fullName" -> {
                String first = trim(user.getFirstName());
                String last = trim(user.getLastName());
                yield ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
            }
            case "email" -> user.getEmail() != null ? user.getEmail().value() : null;
            default -> null;
        };
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static String escapeHtml(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '&' -> b.append("&amp;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#39;");
                default -> b.append(c);
            }
        }
        return b.toString();
    }
}
