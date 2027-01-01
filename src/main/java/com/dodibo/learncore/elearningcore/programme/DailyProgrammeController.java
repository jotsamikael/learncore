package com.dodibo.learncore.elearningcore.programme;

import com.dodibo.learncore.elearningcore.programme.dto.DailyProgrammeResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_SESSION_READ;

@RestController
@RequestMapping("student/programme")
@RequiredArgsConstructor
@Tag(name = "Student Programme")
public class DailyProgrammeController {

    private final DailyProgrammeService dailyProgrammeService;

    @GetMapping("today")
    @PreAuthorize("@authz.can('" + TENANT_SESSION_READ + "')")
    public ResponseEntity<DailyProgrammeResponse> getToday() {
        return ResponseEntity.ok(dailyProgrammeService.getToday());
    }
}
