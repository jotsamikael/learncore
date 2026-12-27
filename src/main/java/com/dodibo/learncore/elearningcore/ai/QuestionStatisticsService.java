package com.dodibo.learncore.elearningcore.ai;

import com.dodibo.learncore.elearningcore.ai.dto.FindQuestionStatisticsQuery;
import com.dodibo.learncore.elearningcore.ai.dto.UserQuestionStatisticsResponse;
import com.dodibo.learncore.elearningcore.session.QuizSessionAnswer;
import com.dodibo.learncore.student.Student;
import org.springframework.data.domain.Page;

import java.util.List;

public interface QuestionStatisticsService {

    Page<UserQuestionStatisticsResponse> getMyStatistics(FindQuestionStatisticsQuery query);

    /** Updates the student's statistics with their corrected answers. Skipped questions do not count as attempts. */
    void recordAnswers(Student student, List<QuizSessionAnswer> answers);
}
