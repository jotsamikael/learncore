package com.dodibo.learncore.elearningcore.competency;

import com.dodibo.learncore.elearningcore.competency.dto.SubjectCompetenciesResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

@RestController
@RequestMapping("student/competencies")
@RequiredArgsConstructor
@Tag(name = "Student Competencies")
public class StudentCompetencyController {

    private final StudentCompetencyService studentCompetencyService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<List<SubjectCompetenciesResponse>> getCompetencies() {
        return ResponseEntity.ok(studentCompetencyService.getCompetencies());
    }
}
