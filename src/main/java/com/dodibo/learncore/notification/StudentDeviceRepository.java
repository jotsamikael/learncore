package com.dodibo.learncore.notification;

import com.dodibo.learncore.notification.dto.Recipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** The three "find" queries leave out blocked accounts, students who refused, and those already notified. */
@Repository
public interface StudentDeviceRepository extends JpaRepository<StudentDevice, Long> {

    Optional<StudentDevice> findByToken(String token);

    void deleteByTokenAndStudent_Id(String token, Long studentId);

    List<StudentDevice> findByStudent_IdIn(Collection<Long> studentIds);

    /** Students who have not finished this daily quiz. */
    @Query("""
            SELECT DISTINCT new com.dodibo.learncore.notification.dto.Recipient(s.id, q.uuid)
            FROM StudentDevice d JOIN d.student s, DailyQuiz q
            WHERE q.id = :quizId AND s.tenant.id = q.tenant.id
              AND s.activated = true AND s.accountLocked = false AND s.dailyQuizReminder = true
              AND NOT EXISTS (SELECT 1 FROM QuizSession qs WHERE qs.user.id = s.id AND qs.dailyQuiz.id = q.id
                              AND qs.status <> SessionStatus.IN_PROGRESS)
              AND NOT EXISTS (SELECT 1 FROM SentNotification n WHERE n.student.id = s.id
                              AND n.type = NotificationType.DAILY_QUIZ_REMINDER AND n.targetUuid = q.uuid)
            """)
    List<Recipient> findForDailyQuiz(@Param("quizId") Long quizId);

    /** Students who have not started this exam. */
    @Query("""
            SELECT DISTINCT new com.dodibo.learncore.notification.dto.Recipient(s.id, q.uuid)
            FROM StudentDevice d JOIN d.student s, WeeklyQuiz q
            WHERE q.id = :quizId AND s.tenant.id = q.tenant.id
              AND s.activated = true AND s.accountLocked = false AND s.weeklyQuizOpening = true
              AND NOT EXISTS (SELECT 1 FROM QuizSession qs WHERE qs.user.id = s.id AND qs.weeklyQuiz.id = q.id)
              AND NOT EXISTS (SELECT 1 FROM SentNotification n WHERE n.student.id = s.id
                              AND n.type = NotificationType.WEEKLY_QUIZ_OPENING AND n.targetUuid = q.uuid)
            """)
    List<Recipient> findForExamOpening(@Param("quizId") Long quizId);

    /** Students whose exam is graded. Their session is the target. */
    @Query("""
            SELECT DISTINCT new com.dodibo.learncore.notification.dto.Recipient(s.id, qs.uuid)
            FROM StudentDevice d JOIN d.student s, QuizSession qs
            WHERE qs.weeklyQuiz.id = :quizId AND qs.user.id = s.id AND qs.isDeleted = false
              AND qs.status = SessionStatus.GRADED
              AND s.activated = true AND s.accountLocked = false AND s.resultsAvailable = true
              AND NOT EXISTS (SELECT 1 FROM SentNotification n WHERE n.student.id = s.id
                              AND n.type = NotificationType.RESULTS_AVAILABLE AND n.targetUuid = qs.uuid)
            """)
    List<Recipient> findForExamResults(@Param("quizId") Long quizId);
}
