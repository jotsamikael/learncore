package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.session.dto.SubmitQuizRequest;
import com.dodibo.learncore.elearningcore.session.dto.SubmittedQuizResponse;

public interface QuizSubmissionService {

    /** Only the first submission counts: sending again changes nothing and returns the same result. */
    SubmittedQuizResponse submit(String sessionUuid, SubmitQuizRequest request);
}
