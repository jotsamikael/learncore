package com.dodibo.learncore.elearningcore.lesson.dto;

/** A lesson without its content, which can be very long. */
public record LessonOutline(
        Long id, String uuid, String title, int position, int completionTime, Boolean premium,
        Long categoryId, String categoryUuid, String categoryName) {
}
