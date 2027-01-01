package com.dodibo.learncore.elearningcore.goal.dto;

import com.dodibo.learncore.elearningcore.goal.StudentGoal;

import java.time.LocalDate;

public record GoalResponse(LocalDate examDate, Integer targetScore, int dailyMinutes, Integer previousScore) {

    public static GoalResponse of(StudentGoal goal) {
        return new GoalResponse(
                goal.getExamDate(), goal.getTargetScore(), goal.getDailyMinutes(), goal.getPreviousScore());
    }
}
