package com.dodibo.learncore.elearningcore.mini_game.dto;

/** One student's totals for one game, calculated by the database. */
public record MiniGameTotals(
        Long miniGameId,
        long gamesPlayed,
        int bestScore,
        long correctAnswers,
        long totalQuestions,
        long durationSeconds
) {
}
