package com.dodibo.learncore.elearningcore.ai;

import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface UserQuestionStatisticsRepository extends JpaRepository<UserQuestionStatistics, Long>,
        JpaSpecificationExecutor<UserQuestionStatistics> {

    List<UserQuestionStatistics> findByUser_IdAndQuestion_IdIn(Long userId, Collection<Long> questionIds);

    /**
     * @param answered students who answered the question at least once
     * @param correct  those whose last answer was right
     */
    record QuestionSuccess(Long questionId, long answered, long correct) {
    }

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository$QuestionSuccess(
                s.question.id, COUNT(s), SUM(CASE WHEN s.sm2Repetitions > 0 THEN 1L ELSE 0L END))
            FROM UserQuestionStatistics s
            WHERE s.question.id IN :questionIds AND s.attempts > 0
            GROUP BY s.question.id
            """)
    List<QuestionSuccess> countSuccesses(@Param("questionIds") Collection<Long> questionIds);

    /**
     * The questions of a competency count for its subject.
     * sm2Repetitions is 0 when the last answer was wrong: see UserQuestionStatistics.recordAnswer.
     */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery(
                c.uuid, c.name, COUNT(s), SUM(CASE WHEN s.sm2Repetitions > 0 THEN 1 ELSE 0 END))
            FROM UserQuestionStatistics s JOIN s.question q JOIN q.category own
            """ + CategoryRepository.JOIN_SUBJECT + """
            WHERE s.user.id = :userId AND s.attempts > 0
              AND q.isDeleted = false AND own.isDeleted = false AND c.isDeleted = false
            GROUP BY c.id, c.uuid, c.name
            """)
    List<CategoryMastery> findMasteryBySubject(@Param("userId") Long userId);

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery(
                c.uuid, c.name, COUNT(s), SUM(CASE WHEN s.sm2Repetitions > 0 THEN 1 ELSE 0 END))
            FROM UserQuestionStatistics s JOIN s.question q JOIN q.category c
            WHERE s.user.id = :userId AND s.attempts > 0
              AND q.isDeleted = false AND c.isDeleted = false AND c.competency = true
            GROUP BY c.id, c.uuid, c.name
            """)
    List<CategoryMastery> findMasteryByCompetency(@Param("userId") Long userId);
}
