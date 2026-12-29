package com.dodibo.learncore.elearningcore.profile.dto;

/**
 * One student's results in one category, calculated by the database.
 *
 * @param answered different questions answered
 * @param mastered those whose last answer was right
 */
public record CategoryMastery(String categoryUuid, String categoryName, long answered, long mastered) {
}
