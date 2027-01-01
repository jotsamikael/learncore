package com.dodibo.learncore.elearningcore.follow_up;

import com.dodibo.learncore.elearningcore.follow_up.dto.FindFollowUpQuery;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentFollowUpResponse;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentProgressResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_STUDENT_PROGRESS_READ;

@RestController
@RequestMapping("admin")
@RequiredArgsConstructor
@Tag(name = "Student Follow-up")
public class StudentFollowUpController {

    private final StudentFollowUpService studentFollowUpService;

    @GetMapping("student-follow-up")
    @PreAuthorize("@authz.can('" + TENANT_STUDENT_PROGRESS_READ + "')")
    public ResponseEntity<StudentFollowUpResponse> getFollowUp(@ParameterObject FindFollowUpQuery query) {
        return ResponseEntity.ok(studentFollowUpService.getFollowUp(query));
    }

    @GetMapping("students/{uuid}/progress")
    @PreAuthorize("@authz.can('" + TENANT_STUDENT_PROGRESS_READ + "')")
    public ResponseEntity<StudentProgressResponse> getProgress(@PathVariable String uuid) {
        return ResponseEntity.ok(studentFollowUpService.getProgress(uuid));
    }
}
