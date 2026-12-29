package com.dodibo.learncore.elearningcore.mini_game.dto;

import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.elearningcore.mini_game.enums.Operation;

import java.util.List;

/**
 * @param type        which screen the app opens
 * @param speedQuiz   null for the other types
 * @param calculation null for the other types
 */
public record MiniGameResponse(
        String uuid,
        String name,
        MiniGameType type,
        int durationSeconds,
        SpeedQuiz speedQuiz,
        Calculation calculation
) {

    /** Both are null when the questions come from every category. */
    public record SpeedQuiz(String categoryUuid, String categoryName) {
    }

    /** @param maxNumber the largest number a sum can contain */
    public record Calculation(List<Operation> operations, int maxNumber) {
    }
}
