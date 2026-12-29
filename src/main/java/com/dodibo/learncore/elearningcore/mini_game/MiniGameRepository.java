package com.dodibo.learncore.elearningcore.mini_game;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MiniGameRepository extends JpaRepository<MiniGame, Long> {

    @EntityGraph(attributePaths = "category")
    List<MiniGame> findByTenant_IdAndIsDeletedFalseOrderByDisplayOrderAscIdAsc(Long tenantId);

    Optional<MiniGame> findByUuidAndTenant_IdAndIsDeletedFalse(String uuid, Long tenantId);
}
