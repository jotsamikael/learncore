package com.dodibo.learncore.elearningcore.mini_game.dto;

import com.dodibo.learncore.elearningcore.mini_game.enums.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** @param maxNumber the largest number a sum can contain */
public record CalculationSettings(
        @NotEmpty List<@NotNull Operation> operations,
        @NotNull @Min(2) @Max(10_000) Integer maxNumber
) {
}
