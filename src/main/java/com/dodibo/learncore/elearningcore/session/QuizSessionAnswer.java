package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.question.Question;
import jakarta.persistence.*;
import lombok.*;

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
}
