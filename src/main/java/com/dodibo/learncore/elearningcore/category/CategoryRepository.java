package com.dodibo.learncore.elearningcore.category;

import com.dodibo.learncore.elearningcore.category.dto.CategoryCount;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long>, JpaSpecificationExecutor<Category> {

    /** For queries with a category "own": joins its subject as "c". The subject of a normal category is itself. */
    String JOIN_SUBJECT = " JOIN Category c ON c.id = CASE WHEN own.competency = true THEN own.parent.id ELSE own.id END ";

    Optional<Category> findBySlugAndTenantId(String slug, Long tenantId);

    Optional<Category> findByUuidAndTenantId(String uuid, Long tenantId);

    Optional<Category> findBySlugAndTenantIdAndUuidNot(String slug, Long tenantId, String uuid);

    Optional<Category> findByUuidAndTenantIdAndIsDeletedFalse(String uuid, Long tenantId);

    @EntityGraph(attributePaths = "language")
    List<Category> findByTenantIdAndIsDeletedFalse(Long tenantId);

    List<Category> findByTenantIdAndParent_IdAndIsDeletedFalseOrderByNameAsc(Long tenantId, Long parentId);

    boolean existsByParent_IdAndIsDeletedFalse(Long parentId);

    boolean existsByParent_IdAndCompetencyTrueAndIsDeletedFalse(Long parentId);

    /** Questions of each category, without those of its sub-categories. Empty categories are not returned. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.category.dto.CategoryCount(q.category.id, COUNT(q))
            FROM Question q WHERE q.tenant.id = :tenantId AND q.isDeleted = false
            GROUP BY q.category.id
            """)
    List<CategoryCount> countQuestions(@Param("tenantId") Long tenantId);
}
