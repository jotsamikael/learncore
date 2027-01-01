package com.dodibo.learncore.elearningcore.question_report.dto;

import com.dodibo.learncore.elearningcore.question_report.enums.ReportReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReportQuestionRequest(
        @NotBlank(message = "questionUuid is mandatory")
        String questionUuid,
        @NotNull(message = "reason is mandatory")
        ReportReason reason,
        @Size(max = 500, message = "comment must be at most 500 characters")
        String comment
) {
}
