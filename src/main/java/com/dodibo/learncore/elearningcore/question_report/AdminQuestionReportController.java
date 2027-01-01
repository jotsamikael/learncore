package com.dodibo.learncore.elearningcore.question_report;

import com.dodibo.learncore.elearningcore.question_report.dto.CloseReportsRequest;
import com.dodibo.learncore.elearningcore.question_report.dto.FindReportsQuery;
import com.dodibo.learncore.elearningcore.question_report.dto.ReportedQuestionResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_QUESTION_REPORT_READ;
import static com.dodibo.learncore.permission.PermissionCodes.TENANT_QUESTION_REPORT_UPDATE;

/** For the staff. Students use {@link QuestionReportController}. */
@RestController
@RequestMapping("admin/question-reports")
@RequiredArgsConstructor
@Tag(name = "Question Reports Management")
public class AdminQuestionReportController {

    private final QuestionReportService questionReportService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_QUESTION_REPORT_READ + "')")
    public ResponseEntity<Page<ReportedQuestionResponse>> getReportedQuestions(@ParameterObject FindReportsQuery query) {
        return ResponseEntity.ok(questionReportService.getReportedQuestions(query));
    }

    @PatchMapping("{questionUuid}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@authz.can('" + TENANT_QUESTION_REPORT_UPDATE + "')")
    public ResponseEntity<Void> closeReports(
            @PathVariable String questionUuid, @RequestBody @Valid CloseReportsRequest request) {
        questionReportService.closeReports(questionUuid, request);
        return ResponseEntity.noContent().build();
    }
}
