package com.dodibo.learncore.elearningcore.profile;

import com.dodibo.learncore.elearningcore.profile.dto.StudentProfileResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

@RestController
@RequestMapping("student/profile")
@RequiredArgsConstructor
@Tag(name = "Student Profile")
public class StudentProfileController {

    private final StudentProfileService studentProfileService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<StudentProfileResponse> getProfile() {
        return ResponseEntity.ok(studentProfileService.getProfile());
    }
}
