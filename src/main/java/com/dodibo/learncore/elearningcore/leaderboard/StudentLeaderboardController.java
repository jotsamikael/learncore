package com.dodibo.learncore.elearningcore.leaderboard;

import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentLeaderboardResponse;
import com.dodibo.learncore.elearningcore.leaderboard.enums.LeaderboardPeriod;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static com.dodibo.learncore.permission.PermissionCodes.TENANT_LEADERBOARD_READ;

/** The student's view of the leaderboard. LeaderboardEntryController is for staff. */
@RestController
@RequestMapping("student/leaderboard")
@RequiredArgsConstructor
@Tag(name = "Student Leaderboard")
public class StudentLeaderboardController {

    private final StudentLeaderboardService studentLeaderboardService;

    @GetMapping
    @PreAuthorize("@authz.can('" + TENANT_LEADERBOARD_READ + "')")
    public ResponseEntity<StudentLeaderboardResponse> getLeaderboard(
            @RequestParam(defaultValue = "WEEK") LeaderboardPeriod period) {
        return ResponseEntity.ok(studentLeaderboardService.getLeaderboard(period));
    }
}
