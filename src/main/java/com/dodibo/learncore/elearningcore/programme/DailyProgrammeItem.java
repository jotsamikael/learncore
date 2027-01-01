package com.dodibo.learncore.elearningcore.programme;

import com.dodibo.learncore.common.UuidGenerator;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.programme.enums.ProgrammeItemType;
import com.dodibo.learncore.elearningcore.session.QuizSession;
import jakarta.persistence.*;
import lombok.*;

/** One step of a programme. Its type says which of the category, the lesson and the daily quiz is set. */
@Entity
@Table(name = "daily_programme_items")
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DailyProgrammeItem {

    @Id
    @GeneratedValue
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    @Builder.Default
    private String uuid = UuidGenerator.generate("pi");

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "programme_id", nullable = false)
    private DailyProgramme programme;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private ProgrammeItemType type;

    /** Null for a lesson. */
    @Column(name = "question_count")
    private Integer questionCount;

    @Column(nullable = false)
    private int minutes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "daily_quiz_id")
    private DailyQuiz dailyQuiz;

    /** The training started from this step (REVIEW and COMPETENCY only); null until then. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_session_id")
    private QuizSession quizSession;

    /** REVIEW only: nothing was left to review, although the student did not start this step. */
    @Column(name = "reviewed_elsewhere", nullable = false)
    private boolean reviewedElsewhere;
}
