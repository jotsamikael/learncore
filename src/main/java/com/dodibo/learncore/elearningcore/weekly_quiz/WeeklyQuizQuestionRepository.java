package com.dodibo.learncore.elearningcore.weekly_quiz;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WeeklyQuizQuestionRepository extends JpaRepository<WeeklyQuizQuestion, Long>,
        JpaSpecificationExecutor<WeeklyQuizQuestion> {

    Optional<WeeklyQuizQuestion> findByWeeklyQuiz_IdAndQuestion_Id(Long weeklyQuizId, Long questionId);

    Optional<WeeklyQuizQuestion> findByIdAndWeeklyQuiz_Tenant_Id(Long id, Long tenantId);

    long countByWeeklyQuiz_Id(Long weeklyQuizId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE weekly_quiz_questions
            SET display_order = display_order + 1
            WHERE weekly_quiz_id = :weeklyQuizId
              AND display_order >= :fromOrder
            ORDER BY display_order DESC
            """)
    void incrementOrdersFrom(@Param("weeklyQuizId") Long weeklyQuizId, @Param("fromOrder") int fromOrder);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE weekly_quiz_questions
            SET display_order = display_order + 1
            WHERE weekly_quiz_id = :weeklyQuizId
              AND display_order >= :newOrder
              AND display_order < :oldOrder
              AND id <> :excludeId
            ORDER BY display_order DESC
            """)
    void shiftOrdersUp(
            @Param("weeklyQuizId") Long weeklyQuizId,
            @Param("newOrder") int newOrder,
            @Param("oldOrder") int oldOrder,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE weekly_quiz_questions
            SET display_order = display_order - 1
            WHERE weekly_quiz_id = :weeklyQuizId
              AND display_order > :oldOrder
              AND display_order <= :newOrder
              AND id <> :excludeId
            ORDER BY display_order ASC
            """)
    void shiftOrdersDown(
            @Param("weeklyQuizId") Long weeklyQuizId,
            @Param("oldOrder") int oldOrder,
            @Param("newOrder") int newOrder,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE weekly_quiz_questions
            SET display_order = display_order - 1
            WHERE weekly_quiz_id = :weeklyQuizId
              AND display_order > :deletedOrder
            ORDER BY display_order ASC
            """)
    void decrementOrdersAbove(@Param("weeklyQuizId") Long weeklyQuizId, @Param("deletedOrder") int deletedOrder);
}
