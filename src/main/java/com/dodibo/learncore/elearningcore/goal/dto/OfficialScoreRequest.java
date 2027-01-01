package com.dodibo.learncore.elearningcore.goal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record OfficialScoreRequest(
        @NotNull(message = "examDate is mandatory")
        LocalDate examDate,
        @NotNull(message = "score is mandatory")
        @Min(value = 0, message = "score must be between 0 and 600")
        @Max(value = 600, message = "score must be between 0 and 600")
        Integer score
) {
}
