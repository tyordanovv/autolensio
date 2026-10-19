package com.autolendio.autolendio_analytics.adapter.out.email;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Derives the plain-text alternative of an email from its HTML. HTML-only mail scores worse
 * with spam filters and is unreadable in text-only clients, but hand-writing a second copy of
 * every template would drift from the HTML the first time someone edits one — so the text part
 * is generated, not authored.
 *
 * <p>Tuned to the markup {@code EmailBrand} produces, not to arbitrary HTML: Outlook conditional
 * comments are dropped (they would duplicate every button label), the hidden preheader is
 * dropped (it is preview text, not content), links keep their URL in parentheses.
 */
final class HtmlToText {

    private static final Pattern HEAD = Pattern.compile("(?is)<head.*?</head>");
    private static final Pattern COMMENT = Pattern.compile("(?s)<!--.*?-->");
    private static final Pattern HIDDEN_DIV = Pattern.compile("(?is)<div[^>]*display:\\s*none[^>]*>.*?</div>");
    private static final Pattern LINK = Pattern.compile("(?is)<a\\b[^>]*href=\"([^\"]*)\"[^>]*>(.*?)</a>");
    private static final Pattern BREAK = Pattern.compile("(?i)<br\\s*/?>");
    private static final Pattern BLOCK_END = Pattern.compile("(?i)</(p|h[1-6]|tr|table|div|li)>");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]+>");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(\\d+);");

    private HtmlToText() {
    }

    static String convert(String html) {
        if (html == null) {
            return "";
        }
        String text = HEAD.matcher(html).replaceAll("");
        text = COMMENT.matcher(text).replaceAll("");
        text = HIDDEN_DIV.matcher(text).replaceAll("");
        text = replaceLinks(text);
        text = BREAK.matcher(text).replaceAll("\n");
        text = BLOCK_END.matcher(text).replaceAll("\n\n");
        text = TAG.matcher(text).replaceAll("");
        text = decodeEntities(text);
        return tidy(text);
    }

    private static String replaceLinks(String html) {
        Matcher m = LINK.matcher(html);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String href = decodeEntities(m.group(1));
            String label = TAG.matcher(m.group(2)).replaceAll("").trim();
            String replacement;
            if (href.startsWith("mailto:") || label.equals(href) || label.isEmpty()) {
                replacement = label.isEmpty() ? href : label;
            } else {
                replacement = label + " (" + href + ")";
            }
            m.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String decodeEntities(String text) {
        String decoded = text
                .replace("&nbsp;", " ")
                .replace("&middot;", "·")
                .replace("&rarr;", "→")
                .replace("&ndash;", "–")
                .replace("&mdash;", "—")
                .replace("&zwnj;", "")
                .replace("&quot;", "\"")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&copy;", "©");
        Matcher m = NUMERIC_ENTITY.matcher(decoded);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            int code = Integer.parseInt(m.group(1));
            // &#847; (combining grapheme joiner) is preheader padding — invisible, drop it.
            String replacement = code == 847 ? "" : new String(Character.toChars(code));
            m.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);
        // Last, so an escaped "&amp;lt;" decodes to the literal "&lt;" the author wrote.
        return out.toString().replace("&amp;", "&");
    }

    private static String tidy(String text) {
        StringBuilder out = new StringBuilder();
        int blankRun = 0;
        for (String line : text.split("\n", -1)) {
            String trimmed = line.replace('\u00A0', ' ').replaceAll("[ \\t]+", " ").trim();
            if (trimmed.isEmpty()) {
                blankRun++;
                if (blankRun > 1 || out.isEmpty()) {
                    continue;
                }
                out.append('\n');
            } else {
                blankRun = 0;
                out.append(trimmed).append('\n');
            }
        }
        return out.toString().trim() + "\n";
    }
}
