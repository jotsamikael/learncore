package com.dodibo.learncore.elearningcore.mini_game.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The type cannot change: the results already saved belong to that kind of game.
 *
 * @param displayOrder the smallest comes first; unchanged when missing
 * @param speedQuiz    required for a SPEED_QUIZ, and refused for the other types
 * @param calculation  required for a CALCULATION, and refused for the other types
 */
public record UpdateMiniGameRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(10) @Max(3600) Integer durationSeconds,
        @Min(0) @Max(1000) Integer displayOrder,
        SpeedQuizSettings speedQuiz,
        @Valid CalculationSettings calculation
) {
}
