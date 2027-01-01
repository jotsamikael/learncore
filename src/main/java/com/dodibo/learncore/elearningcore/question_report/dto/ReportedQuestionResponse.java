package com.dodibo.learncore.elearningcore.question_report.dto;

import com.dodibo.learncore.elearningcore.question_report.enums.ReportReason;

import java.time.LocalDateTime;
import java.util.List;

/**
 * One question with its reports in the requested status.
 *
 * @param mainReason       the most frequent reason, the latest one if several are
 * @param studentsAnswered students who answered this question at least once
 * @param studentsCorrect  those whose last answer was right
 * @param reports          the latest first
 */
public record ReportedQuestionResponse(
        String questionUuid,
        String questionText,
        String categoryUuid,
        String categoryName,
        long reportCount,
        ReportReason mainReason,
        LocalDateTime lastReportedAt,
        long studentsAnswered,
        long studentsCorrect,
        List<Report> reports
) {

    /** @param comment null when the student wrote nothing */
    public record Report(String username, ReportReason reason, String comment, LocalDateTime reportedAt) {
    }
}
