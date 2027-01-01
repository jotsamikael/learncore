package com.dodibo.learncore.elearningcore.follow_up;

import com.dodibo.learncore.elearningcore.follow_up.dto.FindFollowUpQuery;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentFollowUpResponse;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentProgressResponse;

public interface StudentFollowUpService {

    StudentFollowUpResponse getFollowUp(FindFollowUpQuery query);

    StudentProgressResponse getProgress(String studentUuid);
}
