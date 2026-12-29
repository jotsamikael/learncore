package com.dodibo.learncore.elearningcore.home;

import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

@RestController
@RequestMapping("student/home")
@RequiredArgsConstructor
@Tag(name = "Student Home")
public class StudentHomeController {

    private final StudentHomeService studentHomeService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<StudentHomeResponse> getHome() {
        return ResponseEntity.ok(studentHomeService.getHome());
    }
}
