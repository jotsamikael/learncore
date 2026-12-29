package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.session.dto.StartedQuizResponse;
import org.springdoc.core.annotations.ParameterObject;
import com.dodibo.learncore.elearningcore.session.dto.FindQuizSessionQuery;
import com.dodibo.learncore.elearningcore.session.dto.QuizSessionResponse;
import com.dodibo.learncore.elearningcore.session.dto.StartQuizSessionRequest;
import com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse;
import com.dodibo.learncore.elearningcore.session.dto.QuizReviewResponse;
import com.dodibo.learncore.elearningcore.session.dto.SubmitQuizRequest;
import com.dodibo.learncore.elearningcore.session.dto.SubmittedQuizResponse;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_CREATE;
import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

@RestController
@RequestMapping("quiz-sessions")
@RequiredArgsConstructor
@Tag(name = "Quiz Sessions")
public class QuizSessionController {

    private final QuizSessionService quizSessionService;
    private final QuizSubmissionService quizSubmissionService;
    private final QuizResultService quizResultService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@authz.can('" + TENANT_SESSION_CREATE + "')")
    public ResponseEntity<StartedQuizResponse> startSession(@RequestBody @Valid StartQuizSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(quizSessionService.startSession(request));
    }

    /** 200 when the quiz is corrected, 202 when part of the correction comes later. Both mean the answers are saved. */
    @PostMapping("{uuid}/submission")
    @ApiResponse(responseCode = "200", description = "Corrected")
    @ApiResponse(responseCode = "202", description = "Saved, correction still in progress")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_CREATE + "')")
    public ResponseEntity<SubmittedQuizResponse> submit(
            @PathVariable String uuid, @RequestBody @Valid SubmitQuizRequest request) {
        SubmittedQuizResponse response = quizSubmissionService.submit(uuid, request);
        return ResponseEntity
                .status(response.status() == SessionStatus.GRADED ? HttpStatus.OK : HttpStatus.ACCEPTED)
                .body(response);
    }

    @GetMapping("{uuid}/result")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<QuizResultResponse> getResult(@PathVariable String uuid) {
        return ResponseEntity.ok(quizResultService.getResult(uuid));
    }

    @GetMapping("{uuid}/review")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<QuizReviewResponse> getReview(@PathVariable String uuid) {
        return ResponseEntity.ok(quizResultService.getReview(uuid));
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<Page<QuizSessionResponse>> getSessions(@ParameterObject FindQuizSessionQuery query) {
        return ResponseEntity.ok(quizSessionService.getSessions(query));
    }
}
