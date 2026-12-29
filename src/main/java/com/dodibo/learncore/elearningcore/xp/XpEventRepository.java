package com.dodibo.learncore.elearningcore.xp;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface XpEventRepository extends JpaRepository<XpEvent, Long> {

    /** At most one: see the unique key uk_xp_event_source. */
    Optional<XpEvent> findByStudent_IdAndSourceAndSourceUuid(Long studentId, XpSource source, String sourceUuid);
}
