package com.dodibo.learncore.notification;

import com.dodibo.learncore.notification.dto.RegisterDeviceRequest;
import com.dodibo.learncore.notification.dto.RemoveDeviceRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Like /student/notifications, needs no permission: students only manage their own phones. */
@RestController
@RequestMapping("student/devices")
@RequiredArgsConstructor
@Tag(name = "Student Devices")
public class StudentDeviceController {

    private final StudentDeviceService studentDeviceService;

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> registerDevice(@RequestBody @Valid RegisterDeviceRequest request) {
        studentDeviceService.register(request);
        return ResponseEntity.noContent().build();
    }

    /** The token is in the body, because URLs end up in server logs. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> removeDevice(@RequestBody @Valid RemoveDeviceRequest request) {
        studentDeviceService.remove(request.token());
        return ResponseEntity.noContent().build();
    }
}
