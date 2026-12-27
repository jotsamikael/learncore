package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.grading.Grade;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/** One question drawn for a session. Created at the start; the student's answer is added on submission. */
@Entity
@Table(
        name = "quiz_session_answers",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_quiz_session_answer_question", columnNames = {"quiz_session_id", "question_id"})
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

    public void applyGrade(Grade grade) {
        correct = grade.isCorrect();
        score = grade.score();
        maxScore = grade.maxScore();
    }

    public boolean isGraded() {
        return correct != null;
    }

    /** False when the student skipped the question. */
    public boolean isAnswered() {
        return !selectedOptions.isEmpty() || StringUtils.hasText(answerText);
    }
}
