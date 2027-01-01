package com.dodibo.learncore.elearningcore.grading.ai;

import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;

import java.util.Arrays;
import java.util.regex.Pattern;

/** Checks that the words the AI quotes to justify points are really in the student's answer. */
final class EvidenceChecker {

    /** The AI can shorten a quote: "the cause ... is unknown". */
    private static final Pattern ELLIPSIS = Pattern.compile("\\[?(?:…|\\.{3})]?");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]+");

    private EvidenceChecker() {
    }

    static boolean isQuoted(String evidence, String answer) {
        if (evidence == null || evidence.isBlank()) {
            return false;
        }
        if (withoutSpaces(answer).contains(withoutSpaces(evidence))) {
            return true;
        }
        // Case, accents, quote marks and punctuation can change when the AI copies
        String text = lettersAndDigits(answer);
        String[] parts = Arrays.stream(ELLIPSIS.split(evidence))
                .map(EvidenceChecker::lettersAndDigits)
                .filter(part -> !part.isEmpty())
                .toArray(String[]::new);
        return parts.length > 0 && Arrays.stream(parts).allMatch(text::contains);
    }

    private static String withoutSpaces(String value) {
        return WHITESPACE.matcher(value).replaceAll("");
    }

    private static String lettersAndDigits(String value) {
        return NOT_LETTER_OR_DIGIT.matcher(AnswerNormalizer.normalizeText(value)).replaceAll("");
    }
}
