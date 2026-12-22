package com.dodibo.learncore.elearningcore.lesson;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LessonQuestionRepository extends JpaRepository<LessonQuestion, Long>, JpaSpecificationExecutor<LessonQuestion> {

    Optional<LessonQuestion> findByLesson_IdAndQuestion_Id(Long lessonId, Long questionId);

    Optional<LessonQuestion> findByIdAndLesson_Tenant_Id(Long id, Long tenantId);

    long countByLesson_Id(Long lessonId);

    @Query("""
            SELECT lq.question.uuid
            FROM LessonQuestion lq
            WHERE lq.lesson.id = :lessonId
            ORDER BY lq.displayOrder ASC
            """)
    java.util.List<String> findQuestionUuidsByLessonId(@Param("lessonId") Long lessonId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson_questions
            SET display_order = display_order + 1
            WHERE lesson_id = :lessonId
              AND display_order >= :fromOrder
            ORDER BY display_order DESC
            """)
    void incrementOrdersFrom(@Param("lessonId") Long lessonId, @Param("fromOrder") int fromOrder);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson_questions
            SET display_order = display_order + 1
            WHERE lesson_id = :lessonId
              AND display_order >= :newOrder
              AND display_order < :oldOrder
              AND id <> :excludeId
            ORDER BY display_order DESC
            """)
    void shiftOrdersUp(
            @Param("lessonId") Long lessonId,
            @Param("newOrder") int newOrder,
            @Param("oldOrder") int oldOrder,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson_questions
            SET display_order = display_order - 1
            WHERE lesson_id = :lessonId
              AND display_order > :oldOrder
              AND display_order <= :newOrder
              AND id <> :excludeId
            ORDER BY display_order ASC
            """)
    void shiftOrdersDown(
            @Param("lessonId") Long lessonId,
            @Param("oldOrder") int oldOrder,
            @Param("newOrder") int newOrder,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson_questions
            SET display_order = display_order - 1
            WHERE lesson_id = :lessonId
              AND display_order > :deletedOrder
            ORDER BY display_order ASC
            """)
    void decrementOrdersAbove(@Param("lessonId") Long lessonId, @Param("deletedOrder") int deletedOrder);
}
