package com.dodibo.learncore.elearningcore.weekly_quiz;

import com.dodibo.learncore.elearningcore.weekly_quiz.dto.CurrentExamResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

/** The student's view of the exam. WeeklyQuizController is for staff. */
@RestController
@RequestMapping("weekly-quizzes/current")
@RequiredArgsConstructor
@Tag(name = "Current Exam")
public class CurrentExamController {

    private final CurrentExamService currentExamService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<CurrentExamResponse> getCurrentExam() {
        return ResponseEntity.ok(currentExamService.getCurrentExam());
    }
}
