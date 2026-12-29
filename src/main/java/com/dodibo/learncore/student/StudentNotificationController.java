package com.dodibo.learncore.student;

import com.dodibo.learncore.student.dto.NotificationChoices;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Like /users/me, needs no permission: students only change their own choices. */
@RestController
@RequestMapping("student/notifications")
@RequiredArgsConstructor
@Tag(name = "Student Notifications")
public class StudentNotificationController {

    private final StudentNotificationService studentNotificationService;

    @PutMapping
    public ResponseEntity<NotificationChoices> updateChoices(@RequestBody @Valid NotificationChoices choices) {
        return ResponseEntity.ok(studentNotificationService.updateChoices(choices));
    }
}
