package com.dodibo.learncore.elearningcore.goal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Replaces the whole goal: a missing field is erased.
 *
 * @param dailyMinutes 15, 30, 45 or 60
 */
public record GoalRequest(
        LocalDate examDate,
        @Min(value = 0, message = "targetScore must be between 0 and 600")
        @Max(value = 600, message = "targetScore must be between 0 and 600")
        Integer targetScore,
        @NotNull(message = "dailyMinutes is mandatory")
        Integer dailyMinutes,
        @Min(value = 0, message = "previousScore must be between 0 and 600")
        @Max(value = 600, message = "previousScore must be between 0 and 600")
        Integer previousScore
) {
}
