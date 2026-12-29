package com.dodibo.learncore.notification;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Saved just before sending, so that a student is never notified twice about the same thing. */
@Entity
@Table(name = "sent_notifications", uniqueConstraints = @UniqueConstraint(
        name = "uk_sent_notification", columnNames = {"student_id", "notification_type", "target_uuid"}))
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SentNotification {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 30)
    private NotificationType type;

    /** The daily quiz, the exam, or the student's session for the results. */
    @Column(name = "target_uuid", nullable = false)
    private String targetUuid;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;
}
