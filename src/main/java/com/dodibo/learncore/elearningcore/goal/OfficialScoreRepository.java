package com.dodibo.learncore.elearningcore.goal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface OfficialScoreRepository extends JpaRepository<OfficialScore, Long> {

    Optional<OfficialScore> findByStudent_IdAndExamDate(Long studentId, LocalDate examDate);

    List<OfficialScore> findByStudent_IdInOrderByExamDateDesc(Collection<Long> studentIds);

    boolean existsByStudent_IdAndSavedAtGreaterThanEqual(Long studentId, LocalDateTime from);
}
