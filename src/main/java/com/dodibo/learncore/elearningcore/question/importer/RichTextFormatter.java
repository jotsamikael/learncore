package com.dodibo.learncore.elearningcore.question.importer;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Converts plain CSV text into the HTML the question editor stores: one paragraph per line, and
 * formulas written $...$, $$...$$, \(...\) or \[...\] as "math-tex" spans, which the app renders with KaTeX.
 * <p>
 * Everything else is escaped: question text is displayed as trusted HTML, so markup coming from an
 * uploaded file must never reach the page.
 */
final class RichTextFormatter {

    /*
     * Inline $...$: no space just inside the signs and no digit right after the closing one,
     * so that prices such as "$5 et $10" are left alone.
     */
    private static final Pattern FORMULA = Pattern.compile(
            "\\$\\$(?<block>[^$]+?)\\$\\$"
                    + "|\\\\\\[(?<bracket>.+?)\\\\]"
                    + "|\\\\\\((?<paren>.+?)\\\\\\)"
                    + "|(?<!\\\\)\\$(?<inline>(?!\\s)[^$]*?[^$\\s\\\\])\\$(?!\\d)");

    private static final Pattern DECIMAL_COMMA = Pattern.compile("(?<=\\d),(?=\\d)");

    private RichTextFormatter() {
    }

    static String toHtml(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.strip().lines()
                .filter(line -> !line.isBlank())
                .map(line -> "<p>" + formatLine(line.strip()) + "</p>")
                .collect(Collectors.joining());
    }

    private static String formatLine(String line) {
        StringBuilder html = new StringBuilder();
        Matcher matcher = FORMULA.matcher(line);
        int position = 0;
        while (matcher.find()) {
            html.append(plain(line.substring(position, matcher.start())));
            html.append(formula(matcher));
            position = matcher.end();
        }
        return html.append(plain(line.substring(position))).toString();
    }

    private static String formula(Matcher matcher) {
        String display = matcher.group("block") != null ? matcher.group("block") : matcher.group("bracket");
        if (display != null) {
            return "<span class=\"math-tex\">\\[" + tex(display) + "\\]</span>";
        }
        String inline = matcher.group("paren") != null ? matcher.group("paren") : matcher.group("inline");
        return "<span class=\"math-tex\">\\(" + tex(inline) + "\\)</span>";
    }

    /** "1,20" becomes "1{,}20": TeX would otherwise add a space after the decimal comma. */
    private static String tex(String formula) {
        return escape(DECIMAL_COMMA.matcher(formula.strip()).replaceAll("{,}"));
    }

    private static String plain(String text) {
        return escape(text.replace("\\$", "$"));
    }

    private static String escape(String text) {
        // Enough for text between tags. Quotes are kept: escaping every French apostrophe would use up the length limits.
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
