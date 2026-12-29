package com.dodibo.learncore.elearningcore.mini_game.dto;

import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;

/** A game as the staff see it: the same as the students, plus its display order. */
public record AdminMiniGameResponse(
        String uuid,
        String name,
        MiniGameType type,
        int durationSeconds,
        int displayOrder,
        MiniGameResponse.SpeedQuiz speedQuiz,
        MiniGameResponse.Calculation calculation
) {
}
