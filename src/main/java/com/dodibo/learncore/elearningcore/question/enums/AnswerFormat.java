package com.dodibo.learncore.elearningcore.question.enums;

/**
 * How an EXACT_MATCH answer is compared.
 */
public enum AnswerFormat {
    /** Compared as text, ignoring letter case, accents and extra whitespace. */
    TEXT,
    /** Compared as a number ("2,5" and "2.5" are equal), within an optional tolerance. */
    NUMBER
}
