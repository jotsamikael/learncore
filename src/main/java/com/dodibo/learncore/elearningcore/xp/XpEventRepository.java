package com.dodibo.learncore.elearningcore.xp;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface XpEventRepository extends JpaRepository<XpEvent, Long> {
}
