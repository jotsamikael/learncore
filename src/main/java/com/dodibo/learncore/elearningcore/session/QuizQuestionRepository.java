package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** The queries that choose and load the questions of a quiz. */
@Repository
public interface QuizQuestionRepository extends org.springframework.data.repository.Repository<Question, Long> {

    /**
     * Questions a student can train on: only the types the phone can correct, and only if they have a right option.
     * Questions of the current exam or a later one are left out, because training shows the answers.
     *
     * @param examsFrom first week_start whose questions must stay secret
     */
    @Query("""
            SELECT q.id FROM Question q
            WHERE q.tenant.id = :tenantId
              AND q.isDeleted = false
              AND q.questionType IN (QuestionType.MCQ, QuestionType.TRUE_OR_FALSE)
              AND (:difficulty IS NULL OR q.difficultyLevel = :difficulty)
              AND (:anyCategory = true OR q.category.id IN :categoryIds)
              AND EXISTS (SELECT 1 FROM QuestionOption o
                          WHERE o.question = q AND o.correct = true AND o.isDeleted = false)
              AND NOT EXISTS (SELECT 1 FROM WeeklyQuizQuestion w
                              WHERE w.question = q AND w.weeklyQuiz.isDeleted = false
                                AND w.weeklyQuiz.weekStart >= :examsFrom)
              AND (:onlyMistakes = false OR EXISTS (
                      SELECT 1 FROM UserQuestionStatistics s
                      WHERE s.question = q AND s.user.id = :userId AND s.attempts > 0 AND s.sm2Repetitions = 0))
              AND (:onlyBookmarks = false OR EXISTS (
                      SELECT 1 FROM Bookmark b WHERE b.question = q AND b.user.id = :userId))
            """)
    List<Long> findTrainingQuestionIds(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("anyCategory") boolean anyCategory,
            @Param("categoryIds") Collection<Long> categoryIds,
            @Param("difficulty") DifficultyLevel difficulty,
            @Param("examsFrom") LocalDate examsFrom,
            @Param("onlyMistakes") boolean onlyMistakes,
            @Param("onlyBookmarks") boolean onlyBookmarks);

    @Query("SELECT d.question.id FROM DailyQuizQuestion d WHERE d.dailyQuiz.id = :quizId ORDER BY d.displayOrder")
    List<Long> findDailyQuestionIds(@Param("quizId") Long quizId);

    @Query("SELECT w.question.id FROM WeeklyQuizQuestion w WHERE w.weeklyQuiz.id = :quizId ORDER BY w.displayOrder")
    List<Long> findWeeklyQuestionIds(@Param("quizId") Long quizId);

    @Query("SELECT l.question.id FROM LessonQuestion l WHERE l.lesson.id = :lessonId ORDER BY l.displayOrder")
    List<Long> findLessonQuestionIds(@Param("lessonId") Long lessonId);

    /** Loads everything a quiz displays in one query. Without the fetches, each question would cost extra queries. */
    @Query("""
            SELECT q FROM Question q
            JOIN FETCH q.category
            LEFT JOIN FETCH q.writtenAnswerConfig
            WHERE q.id IN :ids
            """)
    List<Question> findAllForQuiz(@Param("ids") Collection<Long> ids);
}
