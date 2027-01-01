package com.dodibo.learncore.elearningcore.goal;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A score a student got at the real exam, as they typed it. */
@Entity
@Table(
        name = "official_scores",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_official_score_student_date", columnNames = {"student_id", "exam_date"})
)
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OfficialScore {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "exam_date", nullable = false)
    private LocalDate examDate;

    @Column(nullable = false)
    private int score;

    @Column(name = "saved_at", nullable = false)
    private LocalDateTime savedAt;
}
