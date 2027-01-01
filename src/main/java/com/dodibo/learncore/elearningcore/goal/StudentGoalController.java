package com.dodibo.learncore.elearningcore.goal;

import com.dodibo.learncore.elearningcore.goal.dto.GoalRequest;
import com.dodibo.learncore.elearningcore.goal.dto.GoalResponse;
import com.dodibo.learncore.elearningcore.goal.dto.OfficialScoreRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Like /student/notifications, needs no permission: students only manage their own goal and scores. */
@RestController
@RequestMapping("student")
@RequiredArgsConstructor
@Tag(name = "Student Goal")
public class StudentGoalController {

    private final StudentGoalService studentGoalService;

    @GetMapping("goal")
    public ResponseEntity<GoalResponse> getGoal() {
        return ResponseEntity.ok(studentGoalService.getGoal());
    }

    @PutMapping("goal")
    public ResponseEntity<GoalResponse> saveGoal(@RequestBody @Valid GoalRequest request) {
        return ResponseEntity.ok(studentGoalService.saveGoal(request));
    }

    @PostMapping("official-scores")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<Void> saveOfficialScore(@RequestBody @Valid OfficialScoreRequest request) {
        studentGoalService.saveOfficialScore(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
