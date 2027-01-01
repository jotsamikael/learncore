package com.dodibo.learncore.elearningcore.session.dto;

import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;

import java.math.BigDecimal;
import java.util.List;

public record QuizReviewResponse(
        String uuid,
        SessionType sessionType,
        SessionStatus status,
        List<Item> items
) {
    /**
     * @param question        same shape as when the quiz starts, always with its correction
     * @param referenceAnswer the expected answer of a written question, null for the others
     */
    public record Item(QuizQuestionResponse question, MyAnswer myAnswer, String referenceAnswer) {
    }

    /**
     * @param answered false when the question was skipped
     * @param correct  null, like score and maxScore, until the answer is corrected
     * @param feedback the AI's comment on a written answer, null for the others
     * @param excluded true when the answer could not be graded: it does not count in the score
     */
    public record MyAnswer(
            boolean answered,
            List<String> selectedOptionUuids,
            String answerText,
            Integer timeSpentSeconds,
            Boolean correct,
            BigDecimal score,
            BigDecimal maxScore,
            String feedback,
            boolean excluded
    ) {
    }
}
