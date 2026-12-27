package com.dodibo.learncore.elearningcore.session.dto;

import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;

import java.time.LocalDateTime;
import java.util.List;

/** @param timeLimitSeconds null when there is no time limit (everything except WEEKLY) */
public record StartedQuizResponse(
        String uuid,
        SessionType sessionType,
        SessionStatus status,
        LocalDateTime startedAt,
        Integer timeLimitSeconds,
        List<QuizQuestionResponse> questions
) {
}
