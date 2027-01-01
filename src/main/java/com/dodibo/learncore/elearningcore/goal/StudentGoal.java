package com.dodibo.learncore.elearningcore.goal;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** What one student prepares for. Everything but the daily time can be unknown. */
@Entity
@Table(
        name = "student_goals",
        uniqueConstraints = @UniqueConstraint(name = "uk_student_goal_student", columnNames = "student_id")
)
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class StudentGoal {

    @Id
    @GeneratedValue
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(name = "exam_date")
    private LocalDate examDate;

    @Column(name = "target_score")
    private Integer targetScore;

    @Column(name = "daily_minutes", nullable = false)
    private int dailyMinutes;

    /** The score of an exam taken before using the app. */
    @Column(name = "previous_score")
    private Integer previousScore;

    public Long daysLeft(LocalDate today) {
        return daysLeft(examDate, today);
    }

    /** 0 on the day of the exam and after it; null without a date. */
    public static Long daysLeft(LocalDate examDate, LocalDate today) {
        return examDate == null ? null : Math.max(0, ChronoUnit.DAYS.between(today, examDate));
    }
}
