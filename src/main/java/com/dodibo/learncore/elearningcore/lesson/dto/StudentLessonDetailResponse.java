package com.dodibo.learncore.elearningcore.lesson.dto;

import java.util.List;

/** @param xpEarned what completing this lesson gave the student; 0 until then */
public record StudentLessonDetailResponse(
        String uuid,
        String title,
        String content,
        int position,
        int estimatedReadMinutes,
        boolean isPremium,
        LessonPathStatus status,
        List<String> exerciseQuestionUuids,
        int xpEarned
) {
}
