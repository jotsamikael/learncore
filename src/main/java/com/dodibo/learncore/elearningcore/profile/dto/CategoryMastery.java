package com.dodibo.learncore.elearningcore.profile.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;

/**
 * One student's results in one category, calculated by the database.
 *
 * @param answered different questions answered, at least 1
 * @param mastered those whose last answer was right
 */
public record CategoryMastery(String categoryUuid, String categoryName, long answered, long mastered) {

    /** With fewer answers, one lucky question (100 %) would say nothing about the student's level. */
    private static final int MIN_ANSWERS = 5;

    public static final Comparator<CategoryMastery> BEST_FIRST = Comparator.comparing(CategoryMastery::percentage).reversed()
            .thenComparing(Comparator.comparing(CategoryMastery::answered).reversed())
            .thenComparing(category -> category.categoryName().strip(), String.CASE_INSENSITIVE_ORDER);

    public boolean reliable() {
        return answered >= MIN_ANSWERS;
    }

    public BigDecimal percentage() {
        return BigDecimal.valueOf(mastered * 100).divide(BigDecimal.valueOf(answered), 2, RoundingMode.HALF_UP);
    }
}
