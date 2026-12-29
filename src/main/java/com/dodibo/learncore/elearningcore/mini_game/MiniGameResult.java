package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.student.Student;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One game played. Rows are only added, never changed. */
@Entity
@Table(
        name = "mini_game_results",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_mini_game_result_client", columnNames = {"student_id", "client_result_id"}),
        indexes = @Index(name = "idx_mini_game_result_student_game", columnList = "student_id, mini_game_id")
)
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MiniGameResult {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    /** Chosen by the phone, so that a game sent twice is recognised. */
    @Column(name = "client_result_id", nullable = false, length = 64)
    private String clientResultId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mini_game_id", nullable = false)
    private MiniGame miniGame;

    @Column(nullable = false)
    private int score;

    @Column(name = "correct_answers", nullable = false)
    private int correctAnswers;

    @Column(name = "total_questions", nullable = false)
    private int totalQuestions;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "played_at", nullable = false)
    private LocalDateTime playedAt;
}
