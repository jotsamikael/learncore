package com.dodibo.learncore.elearningcore.session;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuizSessionAnswerRepository extends JpaRepository<QuizSessionAnswer, Long> {

    @Query("SELECT a.question.id FROM QuizSessionAnswer a WHERE a.quizSession.id = :sessionId ORDER BY a.position")
    List<Long> findQuestionIds(@Param("sessionId") Long sessionId);
}
