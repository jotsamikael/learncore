package com.dodibo.learncore.elearningcore.bookmark;

import java.util.List;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BookmarkRepository extends JpaRepository<Bookmark, Long>, JpaSpecificationExecutor<Bookmark> {

    /** Loads the questions and their categories in the same query. Otherwise each bookmark would cost extra queries. */
    @Override
    @EntityGraph(attributePaths = {"question.category", "question.writtenAnswerConfig"})
    Page<Bookmark> findAll(Specification<Bookmark> spec, Pageable pageable);

    Optional<Bookmark> findByTenant_IdAndUser_IdAndQuestion_Id(Long tenantId, Long userId, Long questionId);

    List<Bookmark> findByUser_IdAndQuestion_IdIn(Long userId, Collection<Long> questionIds);

    Optional<Bookmark> findByUuidAndTenant_IdAndUser_Id(String uuid, Long tenantId, Long userId);
}
