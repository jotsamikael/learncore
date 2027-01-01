package com.dodibo.learncore.elearningcore.follow_up.dto;

import com.dodibo.learncore.elearningcore.goal.dto.GoalResponse;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse.LastActivity;
import com.dodibo.learncore.elearningcore.profile.dto.StudentProfileResponse.Mastery;

import java.time.LocalDate;
import java.util.List;

/**
 * @param goal                null until the student saves one
 * @param officialScores      the latest exam first
 * @param mastery             the subjects with at least one answered question, best first
 * @param weakestCompetencies 5 at most, the weakest first; only those with enough answers
 * @param recentQuizzes       the last 10 submitted, latest first
 */
public record StudentProgressResponse(
        String uuid,
        String username,
        String email,
        GoalResponse goal,
        List<Score> officialScores,
        List<Mastery> mastery,
        List<Mastery> weakestCompetencies,
        List<LastActivity> recentQuizzes
) {
    public record Score(LocalDate examDate, int score) {
    }
}
