package com.dodibo.learncore.elearningcore.question;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface QuestionRepository extends JpaRepository<Question, Long>, JpaSpecificationExecutor<Question> {

    Optional<Question> findByUuidAndTenantId(String uuid, Long tenantId);

    Optional<Question> findByUuidAndTenantIdAndIsDeletedFalse(String uuid, Long tenantId);

    List<Question> findByTenantIdAndUuidInAndIsDeletedFalse(Long tenantId, Collection<String> uuids);

    /** The written config comes too: otherwise each question would cost one more query. */
    @EntityGraph(attributePaths = {"category", "writtenAnswerConfig"})
    List<Question> findWithCategoryByIdIn(Collection<Long> ids);

    /** Used by the question import to recognise questions that are already in the bank. */
    @EntityGraph(attributePaths = {"writtenAnswerConfig"})
    List<Question> findByTenantIdAndIsDeletedFalseAndQuestionTextIn(Long tenantId, Collection<String> questionTexts);

    @EntityGraph(attributePaths = {"writtenAnswerConfig", "writtenAnswerConfig.gradingCriteria", "category"})
    Optional<Question> findWithWrittenConfigByUuidAndTenantIdAndIsDeletedFalse(String uuid, Long tenantId);
}
