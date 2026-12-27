package com.dodibo.learncore.elearningcore.ai;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface UserQuestionStatisticsRepository extends JpaRepository<UserQuestionStatistics, Long>,
        JpaSpecificationExecutor<UserQuestionStatistics> {

    List<UserQuestionStatistics> findByUser_IdAndQuestion_IdIn(Long userId, Collection<Long> questionIds);
}
