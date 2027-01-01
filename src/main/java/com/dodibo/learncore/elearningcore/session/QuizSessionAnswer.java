package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.grading.Grade;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/** One question drawn for a session. Created at the start; the student's answer is added on submission. */
@Entity
@Table(
        name = "quiz_session_answers",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_quiz_session_answer_question", columnNames = {"quiz_session_id", "question_id"}),
        indexes = @Index(name = "idx_quiz_session_answer_next_grading", columnList = "next_grading_at")
)
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class QuizSessionAnswer {

    @Id
    @GeneratedValue
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_session_id", nullable = false)
    private QuizSession quizSession;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    /** Starts at 1. */
    @Column(name = "position", nullable = false)
    private Integer position;

    @ManyToMany
    @JoinTable(
            name = "quiz_session_answer_options",
            joinColumns = @JoinColumn(name = "answer_id"),
            inverseJoinColumns = @JoinColumn(name = "option_id")
    )
    @Builder.Default
    private Set<QuestionOption> selectedOptions = new HashSet<>();

    @Column(name = "answer_text", columnDefinition = "TEXT")
    private String answerText;

    @Column(name = "time_spent_seconds")
    private Integer timeSpentSeconds;

    /** Null until the answer is corrected, like score and maxScore. */
    @Column(name = "correct")
    private Boolean correct;

    @Column(name = "score")
    private BigDecimal score;

    @Column(name = "max_score")
    private BigDecimal maxScore;

    /** The AI's comment for the student. Null for answers corrected without the AI. */
    @Column(name = "grading_feedback", columnDefinition = "TEXT")
    private String gradingFeedback;

    /** How many times the AI failed to grade this answer. */
    @Column(name = "grading_attempts", nullable = false)
    private int gradingAttempts;

    /** Set only while the answer waits for the AI: it is not graded before this moment. */
    @Column(name = "next_grading_at")
    private LocalDateTime nextGradingAt;

    /** The AI never managed to grade it: it counts neither for nor against the student. */
    @Column(name = "excluded", nullable = false)
    private boolean excluded;

    public void applyGrade(Grade grade) {
        correct = grade.isCorrect();
        score = grade.score();
        maxScore = grade.maxScore();
        nextGradingAt = null;
    }

    public void waitForGradingUntil(LocalDateTime moment) {
        nextGradingAt = moment;
    }

    public void exclude() {
        excluded = true;
        nextGradingAt = null;
    }

    public boolean isGraded() {
        return correct != null;
    }

    public boolean isWaitingForGrading() {
        return correct == null && !excluded;
    }

    /** False when the student skipped the question. */
    public boolean isAnswered() {
        return !selectedOptions.isEmpty() || StringUtils.hasText(answerText);
    }
}
