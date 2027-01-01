package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.lesson.dto.CategoryActivity;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface QuizSessionRepository extends JpaRepository<QuizSession, Long>, JpaSpecificationExecutor<QuizSession> {

    Optional<QuizSession> findByUuidAndUser_IdAndIsDeletedFalse(String uuid, Long userId);

    Optional<QuizSession> findByUser_IdAndDailyQuiz_Id(Long userId, Long dailyQuizId);

    Optional<QuizSession> findByUser_IdAndWeeklyQuiz_Id(Long userId, Long weeklyQuizId);

    /** For the types taken once, such as DIAGNOSTIC. */
    Optional<QuizSession> findFirstByUser_IdAndSessionTypeAndIsDeletedFalse(Long userId, SessionType type);

    boolean existsByDailyQuiz_Id(Long dailyQuizId);

    boolean existsByWeeklyQuiz_Id(Long weeklyQuizId);

    /** Corrected attempts at a daily or weekly quiz. Give one id and leave the other null. */
    @Query("""
            SELECT COUNT(s) FROM QuizSession s
            WHERE (s.dailyQuiz.id = :dailyQuizId OR s.weeklyQuiz.id = :weeklyQuizId)
              AND s.status = SessionStatus.GRADED AND s.isDeleted = false
            """)
    long countGraded(@Param("dailyQuizId") Long dailyQuizId, @Param("weeklyQuizId") Long weeklyQuizId);

    @Query("""
            SELECT COUNT(s) FROM QuizSession s
            WHERE (s.dailyQuiz.id = :dailyQuizId OR s.weeklyQuiz.id = :weeklyQuizId)
              AND s.status = SessionStatus.GRADED AND s.isDeleted = false
              AND s.scorePercentage > :score
            """)
    long countBetterScores(@Param("dailyQuizId") Long dailyQuizId, @Param("weeklyQuizId") Long weeklyQuizId,
                           @Param("score") BigDecimal score);

    /** Days on which the student finished a quiz. A quiz sent without any answer does not count. */
    @Query("""
            SELECT DISTINCT CAST(s.completedAt AS LocalDate) FROM QuizSession s
            WHERE s.user.id = :userId AND s.isDeleted = false AND s.completedAt IS NOT NULL
              AND EXISTS (SELECT 1 FROM QuizSessionAnswer a
                          WHERE a.quizSession = s
                            AND (a.selectedOptions IS NOT EMPTY OR TRIM(a.answerText) <> ''))
            """)
    List<LocalDate> findActiveDates(@Param("userId") Long userId);

    /** Training on a competency counts for its subject, where the lessons are. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.lesson.dto.CategoryActivity(c.id, MAX(s.completedAt))
            FROM QuizSession s JOIN s.category own
            """ + CategoryRepository.JOIN_SUBJECT + """
            WHERE s.user.id = :userId AND s.isDeleted = false AND s.completedAt IS NOT NULL
            GROUP BY c.id
            """)
    List<CategoryActivity> findLastActivityByCategory(@Param("userId") Long userId);

    @Query("""
            SELECT COUNT(s) FROM QuizSession s
            WHERE s.user.id = :userId AND s.isDeleted = false AND s.completedAt >= :from
            """)
    long countFinishedSince(@Param("userId") Long userId, @Param("from") LocalDateTime from);

    /** Quizzes not submitted yet have no duration, so they add nothing. */
    @Query("""
            SELECT COALESCE(SUM(s.durationSeconds), 0) FROM QuizSession s
            WHERE s.user.id = :userId AND s.isDeleted = false
            """)
    long sumDurationSeconds(@Param("userId") Long userId);

    /** Submitted quizzes, latest first. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse$LastActivity(
                s.uuid, s.sessionType, COALESCE(l.title, c.name), s.totalQuestions,
                s.status, s.scorePercentage, s.completedAt)
            FROM QuizSession s LEFT JOIN s.lesson l LEFT JOIN s.category c
            WHERE s.user.id = :userId AND s.isDeleted = false AND s.completedAt IS NOT NULL
            ORDER BY s.completedAt DESC, s.id DESC
            """)
    List<StudentHomeResponse.LastActivity> findLastActivities(@Param("userId") Long userId, Limit limit);
}
