package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse;
import com.dodibo.learncore.elearningcore.session.dto.QuizReviewResponse;

/** Reads a submitted quiz. Students only see their own. */
public interface QuizResultService {

    QuizResultResponse getResult(String sessionUuid);

    /** Refused for an exam that still accepts answers: a student could share the corrections. */
    QuizReviewResponse getReview(String sessionUuid);
}
