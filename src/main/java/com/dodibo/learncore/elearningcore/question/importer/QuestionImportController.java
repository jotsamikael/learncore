package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.elearningcore.question.importer.dto.QuestionImportResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_QUESTION_CREATE;

@RestController
@RequestMapping("questions/import")
@RequiredArgsConstructor
@Tag(name = "Question Import")
public class QuestionImportController {

    private final QuestionImportService questionImportService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@authz.can('" + TENANT_QUESTION_CREATE + "')")
    @Operation(summary = "Import questions from a CSV file",
            description = "All-or-nothing: if any row has an error, nothing is saved and every error is returned.")
    public ResponseEntity<QuestionImportResponse> importQuestions(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(questionImportService.importQuestions(file));
    }

    @GetMapping(value = "template", produces = "text/csv")
    @PreAuthorize("@authz.can('" + TENANT_QUESTION_CREATE + "')")
    @Operation(summary = "Download the sample CSV file, with one example per question type and grading strategy")
    public ResponseEntity<Resource> downloadQuestionImportTemplate() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("question-import-template.csv").build().toString())
                .body(questionImportService.getTemplate());
    }
}
