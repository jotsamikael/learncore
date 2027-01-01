package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.category.dto.CategoryCount;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** The queries that choose and load the questions of a quiz. */
@Repository
public interface QuizQuestionRepository extends org.springframework.data.repository.Repository<Question, Long> {

    /**
     * Questions a student can train on: only the types the phone can correct, and only if they have a right option.
     * Questions of the current exam or a later one are left out, because training shows the answers.
     */
    String TRAINING_QUESTIONS = """
            WHERE q.tenant.id = :tenantId
              AND q.isDeleted = false
              AND q.questionType IN (QuestionType.MCQ, QuestionType.TRUE_OR_FALSE)
              AND EXISTS (SELECT 1 FROM QuestionOption o
                          WHERE o.question = q AND o.correct = true AND o.isDeleted = false)
              AND NOT EXISTS (SELECT 1 FROM WeeklyQuizQuestion w
                              WHERE w.question = q AND w.weeklyQuiz.isDeleted = false
                                AND w.weeklyQuiz.weekStart >= :examsFrom)
            """;

    /** The same questions, with their subject as "c". */
    String DIAGNOSTIC_QUESTIONS = "FROM Question q JOIN q.category own " + CategoryRepository.JOIN_SUBJECT
            + TRAINING_QUESTIONS + " AND own.isDeleted = false AND c.isDeleted = false ";

    record SubjectQuestion(Long subjectId, Long questionId) {
    }

    /** The student's last answer to the question was wrong. */
    String IS_A_MISTAKE = """
              EXISTS (
                      SELECT 1 FROM UserQuestionStatistics s
                      WHERE s.question = q AND s.user.id = :userId AND s.attempts > 0 AND s.sm2Repetitions = 0)
            """;

    /** The day of the next review, planned by UserQuestionStatistics.recordAnswer, has come. */
    String IS_DUE = """
              EXISTS (
                      SELECT 1 FROM UserQuestionStatistics s
                      WHERE s.question = q AND s.user.id = :userId AND s.nextReviewAt < :tomorrow)
            """;

    /** @param examsFrom first week_start whose questions must stay secret */
    @Query("SELECT q.id FROM Question q " + TRAINING_QUESTIONS + """
              AND (:difficulty IS NULL OR q.difficultyLevel = :difficulty)
              AND (:anyCategory = true OR q.category.id IN :categoryIds)
              AND (:onlyBookmarks = false OR EXISTS (
                      SELECT 1 FROM Bookmark b WHERE b.question = q AND b.user.id = :userId))
              AND (:onlyMistakes = false OR
            """ + IS_A_MISTAKE + ") AND (:onlyDue = false OR " + IS_DUE + ")")
    List<Long> findTrainingQuestionIds(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("anyCategory") boolean anyCategory,
            @Param("categoryIds") Collection<Long> categoryIds,
            @Param("difficulty") DifficultyLevel difficulty,
            @Param("examsFrom") LocalDate examsFrom,
            @Param("onlyMistakes") boolean onlyMistakes,
            @Param("onlyBookmarks") boolean onlyBookmarks,
            @Param("onlyDue") boolean onlyDue,
            @Param("tomorrow") LocalDateTime tomorrow);

    /** Every question the starting test can ask, subject by subject. */
    @Query("SELECT new com.dodibo.learncore.elearningcore.session.QuizQuestionRepository$SubjectQuestion(c.id, q.id) "
            + DIAGNOSTIC_QUESTIONS + " ORDER BY c.name, c.id")
    List<SubjectQuestion> findDiagnosticQuestions(
            @Param("tenantId") Long tenantId, @Param("examsFrom") LocalDate examsFrom);

    @Query("SELECT COUNT(q) " + DIAGNOSTIC_QUESTIONS)
    long countDiagnosticQuestions(@Param("tenantId") Long tenantId, @Param("examsFrom") LocalDate examsFrom);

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

    /** How many questions the daily quiz would ask: the same rule as when a session starts. */
    @Query("""
            SELECT COUNT(q) FROM DailyQuizQuestion d JOIN d.question q
            WHERE d.dailyQuiz.id = :quizId AND q.isDeleted = false
              AND q.questionType IN (QuestionType.MCQ, QuestionType.TRUE_OR_FALSE)
              AND EXISTS (SELECT 1 FROM QuestionOption o
                          WHERE o.question = q AND o.correct = true AND o.isDeleted = false)
            """)
    long countUsableDailyQuestions(@Param("quizId") Long quizId);

    /** Same for the exam, which also accepts written questions. */
    @Query("""
            SELECT COUNT(q) FROM WeeklyQuizQuestion w JOIN w.question q
            WHERE w.weeklyQuiz.id = :quizId AND q.isDeleted = false
              AND (q.questionType NOT IN (QuestionType.MCQ, QuestionType.TRUE_OR_FALSE)
                   OR EXISTS (SELECT 1 FROM QuestionOption o
                              WHERE o.question = q AND o.correct = true AND o.isDeleted = false))
            """)
    long countUsableWeeklyQuestions(@Param("quizId") Long quizId);

    /** The student's mistakes in each category: what a MISTAKES training can draw. */
    @Query("SELECT new com.dodibo.learncore.elearningcore.category.dto.CategoryCount(q.category.id, COUNT(q)) "
            + "FROM Question q " + TRAINING_QUESTIONS + " AND " + IS_A_MISTAKE + " GROUP BY q.category.id")
    List<CategoryCount> countMistakesByCategory(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("examsFrom") LocalDate examsFrom);

    /** The questions to review today in each category. */
    @Query("SELECT new com.dodibo.learncore.elearningcore.category.dto.CategoryCount(q.category.id, COUNT(q)) "
            + "FROM Question q " + TRAINING_QUESTIONS + " AND " + IS_DUE + " GROUP BY q.category.id")
    List<CategoryCount> countDueByCategory(
            @Param("tenantId") Long tenantId,
            @Param("userId") Long userId,
            @Param("examsFrom") LocalDate examsFrom,
            @Param("tomorrow") LocalDateTime tomorrow);
}
