package com.dodibo.learncore.elearningcore.weekly_quiz;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface WeeklyQuizRepository extends JpaRepository<WeeklyQuiz, Long>, JpaSpecificationExecutor<WeeklyQuiz> {

    Optional<WeeklyQuiz> findByTenant_IdAndWeekStart(Long tenantId, LocalDate weekStart);

    Optional<WeeklyQuiz> findByUuidAndTenant_Id(String uuid, Long tenantId);

    Optional<WeeklyQuiz> findByTenant_IdAndWeekStartAndUuidNot(Long tenantId, LocalDate weekStart, String uuid);

    Optional<WeeklyQuiz> findFirstByTenant_IdAndIsDeletedFalseAndWeekStartBetweenOrderByWeekStartDesc(
            Long tenantId, LocalDate from, LocalDate to);

    List<WeeklyQuiz> findByWeekStartAndIsDeletedFalseAndTenant_ActiveTrue(LocalDate weekStart);

    Optional<WeeklyQuiz> findByUuidAndTenant_IdAndIsDeletedFalse(String uuid, Long tenantId);

    /** For staff changing the quiz: waits for the students starting it, and makes the next ones wait. */
    @Query(value = "SELECT id FROM weekly_quiz WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> lockRow(@Param("id") Long id);

    /**
     * For a student starting the quiz: staff cannot change it meanwhile, but other students can start too.
     * Empty if the quiz was deleted or moved to another date in the meantime.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT q FROM WeeklyQuiz q WHERE q.id = :id AND q.weekStart = :weekStart AND q.isDeleted = false")
    Optional<WeeklyQuiz> lockForStart(@Param("id") Long id, @Param("weekStart") LocalDate weekStart);
}
