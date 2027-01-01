package com.dodibo.learncore.elearningcore.question_report;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportReason;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportStatus;
import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** A problem one student found in one question. A student has at most one open report per question. */
@Entity
@Table(
        name = "question_reports",
        indexes = @Index(name = "idx_question_report_status", columnList = "status, question_id")
)
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class QuestionReport {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportReason reason;

    @Column(name = "report_comment", length = 500)
    private String comment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ReportStatus status = ReportStatus.OPEN;

    @Column(name = "reported_at", nullable = false)
    private LocalDateTime reportedAt;

    /** When the staff resolved or rejected it. */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;
}
