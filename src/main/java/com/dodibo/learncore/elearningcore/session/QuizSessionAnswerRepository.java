package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface QuizSessionAnswerRepository extends JpaRepository<QuizSessionAnswer, Long> {

    @Query("SELECT a.question.id FROM QuizSessionAnswer a WHERE a.quizSession.id = :sessionId ORDER BY a.position")
    List<Long> findQuestionIds(@Param("sessionId") Long sessionId);

    /**
     * Whether a quiz has shown this question to the student and may show its answer.
     *
     * @param oldestSecret see WeeklyQuiz.oldestSecretWeekStart
     */
    @Query("""
            SELECT COUNT(a) > 0 FROM QuizSessionAnswer a JOIN a.quizSession s LEFT JOIN s.weeklyQuiz w
            WHERE s.user.id = :userId AND a.question.id = :questionId
              AND (w.id IS NULL OR w.weekStart < :oldestSecret)
            """)
    boolean wasShownWithAnswer(@Param("userId") Long userId, @Param("questionId") Long questionId,
                               @Param("oldestSecret") LocalDate oldestSecret);

    /** Loads everything the correction needs in one query. */
    @Query("""
            SELECT a FROM QuizSessionAnswer a
            JOIN FETCH a.question q
            LEFT JOIN FETCH q.writtenAnswerConfig w
            LEFT JOIN FETCH w.acceptedAnswers
            WHERE a.quizSession.id = :sessionId
            ORDER BY a.position
            """)
    List<QuizSessionAnswer> findAllForGrading(@Param("sessionId") Long sessionId);

    /** The answers whose turn it is to be graded by the AI, the oldest first. */
    @Query("SELECT a.id FROM QuizSessionAnswer a WHERE a.nextGradingAt <= :now ORDER BY a.nextGradingAt, a.id")
    List<Long> findIdsToGrade(@Param("now") LocalDateTime now, Limit limit);

    /** Loads everything the review displays, except the options, in one query. */
    @Query("""
            SELECT a FROM QuizSessionAnswer a
            JOIN FETCH a.question q
            JOIN FETCH q.category
            LEFT JOIN FETCH q.writtenAnswerConfig
            LEFT JOIN FETCH a.selectedOptions
            WHERE a.quizSession.id = :sessionId
            ORDER BY a.position
            """)
    List<QuizSessionAnswer> findAllForReview(@Param("sessionId") Long sessionId);

    /** One row per subject: the answers of its competencies are added to it. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse$CategoryResult(
                c.uuid, c.name, COUNT(a), SUM(CASE WHEN a.correct = true THEN 1L ELSE 0L END))
            FROM QuizSessionAnswer a JOIN a.question q JOIN q.category own
            """ + CategoryRepository.JOIN_SUBJECT + """
            WHERE a.quizSession.id = :sessionId
            GROUP BY c.id, c.uuid, c.name
            ORDER BY c.name
            """)
    List<QuizResultResponse.CategoryResult> countByCategory(@Param("sessionId") Long sessionId);
}
