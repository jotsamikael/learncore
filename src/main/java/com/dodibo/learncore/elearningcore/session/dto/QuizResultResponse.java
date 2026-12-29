package com.dodibo.learncore.elearningcore.session.dto;

import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * While the status is GRADING, the scores and the rank are null, xpEarned is 0 and byCategory is empty.
 *
 * @param rank              DAILY and WEEKLY only; students with the same score share the same rank
 * @param participants      DAILY and WEEKLY only: how many students have a corrected attempt
 * @param reviewAvailableAt WEEKLY only: before this moment, the review is refused
 */
public record QuizResultResponse(
        String uuid,
        SessionType sessionType,
        SessionStatus status,
        LocalDateTime completedAt,
        Integer totalQuestions,
        Integer correctAnswers,
        BigDecimal scorePercentage,
        Integer durationSeconds,
        Integer xpEarned,
        Long rank,
        Long participants,
        LocalDateTime reviewAvailableAt,
        List<CategoryResult> byCategory
) {
    public record CategoryResult(
            String categoryUuid, String categoryName, long totalQuestions, long correctAnswers) {
    }
}
