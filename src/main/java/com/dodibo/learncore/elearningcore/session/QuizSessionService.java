package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.session.dto.FindQuizSessionQuery;
import com.dodibo.learncore.elearningcore.session.dto.QuizSessionResponse;
import com.dodibo.learncore.elearningcore.session.dto.StartQuizSessionRequest;
import com.dodibo.learncore.elearningcore.session.dto.StartedQuizResponse;
import org.springframework.data.domain.Page;

public interface QuizSessionService {

    /** DAILY and WEEKLY allow one attempt: starting again returns the same session and questions. */
    StartedQuizResponse startSession(StartQuizSessionRequest request);

    Page<QuizSessionResponse> getSessions(FindQuizSessionQuery query);
}
