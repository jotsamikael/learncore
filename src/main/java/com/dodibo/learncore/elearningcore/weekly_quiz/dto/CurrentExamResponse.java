package com.dodibo.learncore.elearningcore.weekly_quiz.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * The open exam, as a student sees it. The questions only come when the exam is started.
 *
 * @param reviewAvailableAt when the answers can be reviewed
 * @param startedAt         null until the student starts the exam, like sessionUuid
 */
public record CurrentExamResponse(
        String uuid,
        LocalDate weekStart,
        LocalDateTime closesAt,
        LocalDateTime reviewAvailableAt,
        int durationMinutes,
        long questionCount,
        ExamStatus myStatus,
        LocalDateTime startedAt,
        String sessionUuid
) {
}
