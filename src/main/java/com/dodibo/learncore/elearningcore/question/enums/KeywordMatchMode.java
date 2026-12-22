package com.dodibo.learncore.elearningcore.question.enums;

/**
 * How a grading criterion's keywords must appear in the answer to earn its points.
 */
public enum KeywordMatchMode {
    /** The keywords are synonyms: one of them is enough. */
    ANY,
    /** Every keyword must appear. */
    ALL
}
