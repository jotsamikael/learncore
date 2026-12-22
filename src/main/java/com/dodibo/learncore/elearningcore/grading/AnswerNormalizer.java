package com.dodibo.learncore.elearningcore.grading;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Puts written answers into a canonical form so they can be compared fairly.
 */
public final class AnswerNormalizer {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    // Plain, thin and narrow no-break spaces: French writes "1 000,5" with any of them.
    private static final Pattern NUMBER_GROUPING_SPACES = Pattern.compile("[\\s\\u00A0\\u2009\\u202F]");

    private AnswerNormalizer() {
    }

    /**
     * Text form used for matching: letter case, accents and surrounding or repeated whitespace
     * are ignored. "  Élève  Studieux " becomes "eleve studieux".
     * Ligatures œ/æ are expanded so "cœur" matches "coeur".
     */
    public static String normalizeText(String value) {
        if (value == null) {
            return "";
        }
        String text = value.replace("œ", "oe").replace("Œ", "OE").replace("æ", "ae").replace("Æ", "AE");
        text = Normalizer.normalize(text, Normalizer.Form.NFD);
        text = DIACRITICS.matcher(text).replaceAll("");
        text = WHITESPACE.matcher(text).replaceAll(" ").trim();
        return text.toLowerCase(Locale.ROOT);
    }

    /**
     * Reads a number written the French or English way: "2,5", "2.5", "1 000,5", "-3".
     * Returns empty when the value is not a single plain number.
     */
    public static Optional<BigDecimal> parseNumber(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String text = NUMBER_GROUPING_SPACES.matcher(value).replaceAll("").replace(',', '.');
        if (text.isEmpty() || text.chars().filter(c -> c == '.').count() > 1) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BigDecimal(text));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
