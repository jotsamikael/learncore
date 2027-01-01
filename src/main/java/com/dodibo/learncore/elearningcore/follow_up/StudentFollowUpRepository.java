package com.dodibo.learncore.elearningcore.follow_up;

import com.dodibo.learncore.student.Student;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** What the follow-up needs about all the students of a tenant, in one query for each kind of data. */
@org.springframework.stereotype.Repository
interface StudentFollowUpRepository extends Repository<Student, Long> {

    record StudentRow(Long id, String uuid, String username, String email, LocalDateTime registeredAt,
                      Long goalId, LocalDate examDate) {
    }

    record LastDate(Long studentId, LocalDateTime at) {
    }

    record FirstProgramme(Long studentId, LocalDate date) {
    }

    record ProgrammesDone(Long studentId, long count) {
    }

    /** Accounts blocked or never activated are left out: nobody expects them to work. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository$StudentRow(
                s.id, s.uuid, s.username, s.email, s.createdDate, g.id, g.examDate)
            FROM Student s LEFT JOIN StudentGoal g ON g.student = s
            WHERE s.tenant.id = :tenantId AND s.isDeleted = false AND s.activated = true AND s.accountLocked = false
            """)
    List<StudentRow> findStudents(@Param("tenantId") Long tenantId);

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository$LastDate(q.user.id, MAX(q.completedAt))
            FROM QuizSession q
            WHERE q.tenant.id = :tenantId AND q.isDeleted = false AND q.completedAt IS NOT NULL
            GROUP BY q.user.id
            """)
    List<LastDate> findLastQuizzes(@Param("tenantId") Long tenantId);

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository$LastDate(p.user.id, MAX(p.completedAt))
            FROM UserLessonProgress p WHERE p.user.tenant.id = :tenantId
            GROUP BY p.user.id
            """)
    List<LastDate> findLastLessons(@Param("tenantId") Long tenantId);

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository$FirstProgramme(p.student.id, MIN(p.date))
            FROM DailyProgramme p WHERE p.student.tenant.id = :tenantId
            GROUP BY p.student.id
            """)
    List<FirstProgramme> findFirstProgrammes(@Param("tenantId") Long tenantId);

    /**
     * Programmes without any step left to do, by the same rules as DailyProgrammeServiceImpl.isDone and
     * canStillBeDone. A lesson completed after the day of the programme does not count for that day.
     */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository$ProgrammesDone(p.student.id, COUNT(p))
            FROM DailyProgramme p
            WHERE p.student.tenant.id = :tenantId AND p.date >= :from
              AND NOT EXISTS (
                  SELECT 1 FROM DailyProgrammeItem i
                  LEFT JOIN i.quizSession started LEFT JOIN i.category c LEFT JOIN i.lesson l LEFT JOIN i.dailyQuiz d
                  WHERE i.programme = p AND (
                      (i.type IN (ProgrammeItemType.REVIEW, ProgrammeItemType.COMPETENCY)
                          AND i.reviewedElsewhere = false
                          AND (started.id IS NULL OR started.status = SessionStatus.IN_PROGRESS)
                          AND (c.id IS NULL OR c.isDeleted = false))
                      OR (i.type = ProgrammeItemType.LESSON AND l.isDeleted = false
                          AND NOT EXISTS (SELECT 1 FROM UserLessonProgress done
                                          WHERE done.user.id = p.student.id AND done.lesson.id = l.id
                                            AND CAST(done.completedAt AS LocalDate) <= p.date))
                      OR (i.type = ProgrammeItemType.DAILY_QUIZ AND d.isDeleted = false AND d.quizDate = p.date
                          AND NOT EXISTS (SELECT 1 FROM QuizSession q
                                          WHERE q.user.id = p.student.id AND q.dailyQuiz.id = d.id
                                            AND q.status <> SessionStatus.IN_PROGRESS))))
            GROUP BY p.student.id
            """)
    List<ProgrammesDone> countProgrammesDone(@Param("tenantId") Long tenantId, @Param("from") LocalDate from);

    Optional<Student> findByUuidAndTenant_Id(String uuid, Long tenantId);
}
