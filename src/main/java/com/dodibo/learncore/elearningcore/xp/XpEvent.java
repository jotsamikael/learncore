package com.dodibo.learncore.elearningcore.xp;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One XP gain. Rows are only added, never changed: together they explain the student's total. */
@Entity
@Table(
        name = "xp_events",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_xp_event_source", columnNames = {"student_id", "source", "source_uuid"}),
        indexes = @Index(name = "idx_xp_event_student_date", columnList = "student_id, earned_at")
)
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class XpEvent {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(nullable = false)
    private int amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private XpSource source;

    @Column(name = "source_uuid", nullable = false)
    private String sourceUuid;

    @Column(name = "earned_at", nullable = false)
    private LocalDateTime earnedAt;
}
