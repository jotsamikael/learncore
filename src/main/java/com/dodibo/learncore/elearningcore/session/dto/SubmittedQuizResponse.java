package com.dodibo.learncore.elearningcore.session.dto;

import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;

import java.math.BigDecimal;

/** While the status is GRADING, correctAnswers and scorePercentage are null and xpEarned is 0. */
public record SubmittedQuizResponse(
        String uuid,
        SessionStatus status,
        Integer totalQuestions,
        Integer correctAnswers,
        BigDecimal scorePercentage,
        Integer durationSeconds,
        Integer xpEarned
) {
}
