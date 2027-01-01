package com.dodibo.learncore.elearningcore.programme;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface DailyProgrammeItemRepository extends JpaRepository<DailyProgrammeItem, Long> {

    Optional<DailyProgrammeItem> findByUuidAndProgramme_Student_IdAndProgramme_Date(
            String uuid, Long studentId, LocalDate date);
}
