package com.dodibo.learncore.student;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Deletes a student and everything saved about them. */
@Component
@RequiredArgsConstructor
public class StudentDataEraser {

    /**
     * In this order: a row can only go once nothing points to it any more.
     * A new table with a user_id or student_id must be added here. MySqlMigrationIT fails until it is.
     */
    public static final List<String> DELETES = List.of(
            "DELETE FROM daily_programme_items WHERE programme_id IN "
                    + "(SELECT p.id FROM daily_programmes p WHERE p.student_id = :id)",
            "DELETE FROM daily_programmes WHERE student_id = :id",
            "DELETE FROM quiz_session_answer_options WHERE answer_id IN (SELECT a.id FROM quiz_session_answers a "
                    + "JOIN quiz_session s ON s.id = a.quiz_session_id WHERE s.user_id = :id)",
            "DELETE FROM quiz_session_answers WHERE quiz_session_id IN "
                    + "(SELECT s.id FROM quiz_session s WHERE s.user_id = :id)",
            "DELETE FROM quiz_session WHERE user_id = :id",
            "DELETE FROM xp_events WHERE student_id = :id",
            "DELETE FROM mini_game_results WHERE student_id = :id",
            "DELETE FROM student_devices WHERE student_id = :id",
            "DELETE FROM sent_notifications WHERE student_id = :id",
            "DELETE FROM question_reports WHERE student_id = :id",
            "DELETE FROM student_goals WHERE student_id = :id",
            "DELETE FROM official_scores WHERE student_id = :id",
            "DELETE FROM bookmark WHERE user_id = :id",
            "DELETE FROM leaderboard_entry WHERE user_id = :id",
            "DELETE FROM user_lesson_progress WHERE user_id = :id",
            "DELETE FROM user_question_stats WHERE user_id = :id",
            "DELETE FROM tokens WHERE user_id = :id",
            "DELETE FROM refresh_tokens WHERE user_id = :id",
            "DELETE FROM user_roles WHERE user_id = :id",
            "DELETE FROM students WHERE id = :id",
            "DELETE FROM users WHERE id = :id");

    private final EntityManager entityManager;

    @Transactional(propagation = Propagation.MANDATORY)
    public void erase(Long studentId) {
        for (String delete : DELETES) {
            entityManager.createNativeQuery(delete).setParameter("id", studentId).executeUpdate();
        }
        entityManager.clear(); // forgets the student, who is no longer in the database
    }
}
