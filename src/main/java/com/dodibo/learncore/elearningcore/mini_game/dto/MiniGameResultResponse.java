package com.dodibo.learncore.elearningcore.mini_game.dto;

/**
 * @param bestScore the student's best score in this game, this result included
 * @param newRecord true when this score beats all their other games
 */
public record MiniGameResultResponse(
        String gameUuid,
        int score,
        int bestScore,
        boolean newRecord
) {
}
