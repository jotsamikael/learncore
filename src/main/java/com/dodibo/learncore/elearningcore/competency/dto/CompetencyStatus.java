package com.dodibo.learncore.elearningcore.competency.dto;

import com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery;

import java.math.BigDecimal;

/** UNKNOWN: too few answers to say anything. */
public enum CompetencyStatus {
    UNKNOWN, TO_WORK, CONSOLIDATE, MASTERED;

    private static final BigDecimal CONSOLIDATE_FROM = BigDecimal.valueOf(50);
    private static final BigDecimal MASTERED_FROM = BigDecimal.valueOf(80);

    public static CompetencyStatus of(CategoryMastery mastery) {
        if (!mastery.reliable()) {
            return UNKNOWN;
        }
        BigDecimal percentage = mastery.percentage();
        if (percentage.compareTo(MASTERED_FROM) >= 0) {
            return MASTERED;
        }
        return percentage.compareTo(CONSOLIDATE_FROM) >= 0 ? CONSOLIDATE : TO_WORK;
    }
}
