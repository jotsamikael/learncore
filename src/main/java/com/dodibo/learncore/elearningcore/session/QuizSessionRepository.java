package com.dodibo.learncore.elearningcore.session;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface QuizSessionRepository extends JpaRepository<QuizSession, Long>, JpaSpecificationExecutor<QuizSession> {

    Optional<QuizSession> findByUuidAndUser_IdAndIsDeletedFalse(String uuid, Long userId);

    Optional<QuizSession> findByUser_IdAndDailyQuiz_Id(Long userId, Long dailyQuizId);

    Optional<QuizSession> findByUser_IdAndWeeklyQuiz_Id(Long userId, Long weeklyQuizId);
}
