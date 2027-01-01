package com.dodibo.learncore.elearningcore.session.dto;

import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.session.enums.TrainingMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * DAILY, WEEKLY and DIAGNOSTIC need only the type: the server finds or draws the quiz.
 *
 * @param lessonUuid    LESSON only, required there
 * @param categoryUuid  TRAINING only; all categories when missing
 * @param mode          TRAINING only; RANDOM when missing
 * @param difficulty    TRAINING only; every level when missing
 * @param questionCount TRAINING only; 15 when missing
 * @param programmeItemUuid TRAINING only: a REVIEW or COMPETENCY step of today's programme, which then decides
 *                          of all the rest
 */
public record StartQuizSessionRequest(
        @NotNull(message = "sessionType is mandatory")
        SessionType sessionType,
        String lessonUuid,
        String categoryUuid,
        TrainingMode mode,
        DifficultyLevel difficulty,
        @Min(value = 1, message = "questionCount must be at least 1")
        @Max(value = 50, message = "questionCount must be at most 50")
        Integer questionCount,
        String programmeItemUuid
) {
}
