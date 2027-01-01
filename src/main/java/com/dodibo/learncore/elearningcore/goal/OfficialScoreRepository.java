package com.dodibo.learncore.elearningcore.goal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface OfficialScoreRepository extends JpaRepository<OfficialScore, Long> {

    Optional<OfficialScore> findByStudent_IdAndExamDate(Long studentId, LocalDate examDate);

    boolean existsByStudent_IdAndSavedAtGreaterThanEqual(Long studentId, LocalDateTime from);
}
