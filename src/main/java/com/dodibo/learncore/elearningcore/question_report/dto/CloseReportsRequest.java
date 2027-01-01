package com.dodibo.learncore.elearningcore.question_report.dto;

import com.dodibo.learncore.elearningcore.question_report.enums.ReportStatus;
import jakarta.validation.constraints.NotNull;

/** @param status RESOLVED or REJECTED */
public record CloseReportsRequest(
        @NotNull(message = "status is mandatory")
        ReportStatus status
) {
}
