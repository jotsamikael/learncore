package com.dodibo.learncore.elearningcore.question_report;

import com.dodibo.learncore.elearningcore.question_report.dto.CloseReportsRequest;
import com.dodibo.learncore.elearningcore.question_report.dto.FindReportsQuery;
import com.dodibo.learncore.elearningcore.question_report.dto.ReportQuestionRequest;
import com.dodibo.learncore.elearningcore.question_report.dto.ReportedQuestionResponse;
import org.springframework.data.domain.Page;

public interface QuestionReportService {

    /** A second report from the same student replaces their first one while it is open. */
    void report(ReportQuestionRequest request);

    Page<ReportedQuestionResponse> getReportedQuestions(FindReportsQuery query);

    /** Closes every open report of the question. */
    void closeReports(String questionUuid, CloseReportsRequest request);
}
