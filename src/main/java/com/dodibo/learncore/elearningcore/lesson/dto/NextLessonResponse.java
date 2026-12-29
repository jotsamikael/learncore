package com.dodibo.learncore.elearningcore.lesson.dto;

/**
 * @param position     rank of the lesson in its subject, starting at 1
 * @param totalLessons number of lessons in the subject
 */
public record NextLessonResponse(
        String uuid,
        String title,
        String categoryUuid,
        String categoryName,
        int position,
        int totalLessons,
        int estimatedReadMinutes
) {
}
