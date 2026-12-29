package com.dodibo.learncore.elearningcore.category.dto;

/**
 * A subject of the Cours screen.
 *
 * @param sectionName      name of the parent category, to group the subjects; null without a parent
 * @param completedLessons among totalLessons: both match what the lesson path of this category shows
 * @param mistakesToReview questions a MISTAKES training on this category can draw
 */
public record StudentCategoryResponse(
        String uuid,
        String name,
        String slug,
        String imageUrl,
        String sectionName,
        long completedLessons,
        long totalLessons,
        long mistakesToReview
) {
}
