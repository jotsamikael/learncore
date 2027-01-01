package com.dodibo.learncore.elearningcore.question_report;

import com.dodibo.learncore.elearningcore.question_report.dto.ReportQuestionRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_QUESTION_REPORT_CREATE;

/** For the students. The staff use {@link AdminQuestionReportController}. */
@RestController
@RequestMapping("question-reports")
@RequiredArgsConstructor
@Tag(name = "Question Reports")
public class QuestionReportController {

    private final QuestionReportService questionReportService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@authz.can('" + TENANT_QUESTION_REPORT_CREATE + "')")
    public ResponseEntity<Void> reportQuestion(@RequestBody @Valid ReportQuestionRequest request) {
        questionReportService.report(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
