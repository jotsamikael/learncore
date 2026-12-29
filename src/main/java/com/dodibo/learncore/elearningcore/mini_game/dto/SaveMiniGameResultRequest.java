package com.dodibo.learncore.elearningcore.mini_game.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * @param clientResultId created by the phone (a random UUID) and kept when it sends the same game again
 * @param correct        right answers
 * @param total          questions answered, right or wrong
 * @param playedAt       end of the game, with its time zone ("2026-12-22T10:36:20Z"); now when missing
 */
public record SaveMiniGameResultRequest(
        @NotBlank(message = "clientResultId is mandatory")
        @Size(max = 64, message = "clientResultId is limited to 64 characters")
        String clientResultId,
        @NotNull(message = "score is mandatory")
        @Min(value = 0, message = "score cannot be negative")
        @Max(value = 100_000, message = "score is limited to 100000")
        Integer score,
        @NotNull(message = "correct is mandatory")
        @Min(value = 0, message = "correct cannot be negative")
        Integer correct,
        @NotNull(message = "total is mandatory")
        @Min(value = 0, message = "total cannot be negative")
        @Max(value = 1000, message = "total is limited to 1000")
        Integer total,
        @NotNull(message = "durationSeconds is mandatory")
        @Min(value = 0, message = "durationSeconds cannot be negative")
        @Max(value = 3600, message = "durationSeconds is limited to 3600")
        Integer durationSeconds,
        Instant playedAt
) {
}
