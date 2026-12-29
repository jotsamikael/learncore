package com.dodibo.learncore.elearningcore.daily_quiz;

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
public interface DailyQuizRepository extends JpaRepository<DailyQuiz, Long>, JpaSpecificationExecutor<DailyQuiz> {

    Optional<DailyQuiz> findByTenant_IdAndQuizDate(Long tenantId, LocalDate quizDate);

    Optional<DailyQuiz> findByUuidAndTenant_Id(String uuid, Long tenantId);

    Optional<DailyQuiz> findByTenant_IdAndQuizDateAndUuidNot(Long tenantId, LocalDate quizDate, String uuid);

    List<DailyQuiz> findByQuizDateAndIsDeletedFalseAndTenant_ActiveTrue(LocalDate quizDate);

    Optional<DailyQuiz> findByUuidAndTenant_IdAndIsDeletedFalse(String uuid, Long tenantId);

    /** For staff changing the quiz: waits for the students starting it, and makes the next ones wait. */
    @Query(value = "SELECT id FROM daily_quiz WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> lockRow(@Param("id") Long id);

    /**
     * For a student starting the quiz: staff cannot change it meanwhile, but other students can start too.
     * Empty if the quiz was deleted or moved to another date in the meantime.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT q FROM DailyQuiz q WHERE q.id = :id AND q.quizDate = :quizDate AND q.isDeleted = false")
    Optional<DailyQuiz> lockForStart(@Param("id") Long id, @Param("quizDate") LocalDate quizDate);
}
