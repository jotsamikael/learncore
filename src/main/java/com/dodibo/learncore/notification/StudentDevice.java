package com.dodibo.learncore.notification;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A phone where a student is signed in. */
@Entity
@Table(name = "student_devices",
        uniqueConstraints = @UniqueConstraint(name = "uk_student_device_token", columnNames = "token"))
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StudentDevice {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    /** Given to the app by Firebase. It is the address of this app on this phone. */
    @Column(nullable = false, length = 512)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DevicePlatform platform;

    /** The last time the app sent this token. */
    @Column(name = "registered_at", nullable = false)
    private LocalDateTime registeredAt;
}
