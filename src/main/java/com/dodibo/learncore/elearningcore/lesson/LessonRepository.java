package com.dodibo.learncore.elearningcore.lesson;

import com.dodibo.learncore.elearningcore.lesson.dto.CategoryLessonCount;
import com.dodibo.learncore.elearningcore.lesson.dto.LessonOutline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LessonRepository extends JpaRepository<Lesson, Long>, JpaSpecificationExecutor<Lesson> {

    Optional<Lesson> findByUuidAndTenant_Id(String uuid, Long tenantId);

    Optional<Lesson> findByUuidAndTenant_IdAndIsDeletedFalse(String uuid, Long tenantId);

    long countByCategory_IdAndIsDeletedFalse(Long categoryId);

    List<Lesson> findByCategory_IdAndIsDeletedFalseOrderByPositionAsc(Long categoryId);

    Optional<Lesson> findByCategory_IdAndPositionAndIsDeletedFalse(Long categoryId, int position);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson
            SET position = position + 1
            WHERE category_id = :categoryId
              AND is_deleted = false
              AND position >= :fromPosition
            ORDER BY position DESC
            """)
    void incrementPositionsFrom(
            @Param("categoryId") Long categoryId,
            @Param("fromPosition") int fromPosition
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson
            SET position = position + 1
            WHERE category_id = :categoryId
              AND is_deleted = false
              AND position >= :newPosition
              AND position < :oldPosition
              AND id <> :excludeId
            ORDER BY position DESC
            """)
    void shiftPositionsUp(
            @Param("categoryId") Long categoryId,
            @Param("newPosition") int newPosition,
            @Param("oldPosition") int oldPosition,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson
            SET position = position - 1
            WHERE category_id = :categoryId
              AND is_deleted = false
              AND position > :oldPosition
              AND position <= :newPosition
              AND id <> :excludeId
            ORDER BY position ASC
            """)
    void shiftPositionsDown(
            @Param("categoryId") Long categoryId,
            @Param("oldPosition") int oldPosition,
            @Param("newPosition") int newPosition,
            @Param("excludeId") Long excludeId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    // Native so it can use ORDER BY: MySQL checks unique keys row by row during an UPDATE,
    // so rows must move into a free slot first (DESC when incrementing, ASC when decrementing).
    @Query(nativeQuery = true, value = """
            UPDATE lesson
            SET position = position - 1
            WHERE category_id = :categoryId
              AND is_deleted = false
              AND position > :deletedPosition
            ORDER BY position ASC
            """)
    void decrementPositionsAbove(
            @Param("categoryId") Long categoryId,
            @Param("deletedPosition") int deletedPosition
    );

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.lesson.dto.LessonOutline(
                l.id, l.uuid, l.title, l.position, l.completionTime, l.isPremium, c.id, c.uuid, c.name)
            FROM Lesson l JOIN l.category c
            WHERE l.tenant.id = :tenantId AND l.isDeleted = false AND c.isDeleted = false
            ORDER BY c.name, c.id, l.position
            """)
    List<LessonOutline> findOutlines(@Param("tenantId") Long tenantId);

    /** Lessons of each category, and how many of them the student has completed. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.lesson.dto.CategoryLessonCount(l.category.id, COUNT(l), COUNT(p))
            FROM Lesson l LEFT JOIN UserLessonProgress p ON p.lesson = l AND p.user.id = :userId
            WHERE l.tenant.id = :tenantId AND l.isDeleted = false
            GROUP BY l.category.id
            """)
    List<CategoryLessonCount> countByCategory(@Param("tenantId") Long tenantId, @Param("userId") Long userId);
}
