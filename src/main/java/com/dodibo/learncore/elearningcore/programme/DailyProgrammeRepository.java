package com.dodibo.learncore.elearningcore.programme;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface DailyProgrammeRepository extends JpaRepository<DailyProgramme, Long> {

    /** With everything the steps display, in one query. */
    @EntityGraph(attributePaths = {
            "items", "items.category", "items.lesson", "items.dailyQuiz", "items.quizSession"})
    Optional<DailyProgramme> findByStudent_IdAndDate(Long studentId, LocalDate date);
}
