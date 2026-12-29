package com.dodibo.learncore.elearningcore.mini_game.dto;

import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;

import java.math.BigDecimal;
import java.util.List;

/** @param games the tenant's games that can be played, or that the student already played */
public record MiniGameStatsResponse(
        long gamesPlayed,
        long totalDurationSeconds,
        List<GameStats> games
) {

    /**
     * @param bestScore          null if never played
     * @param accuracyPercentage right answers out of all the answers given; null if there are none
     */
    public record GameStats(
            String gameUuid,
            String name,
            MiniGameType type,
            long gamesPlayed,
            Integer bestScore,
            BigDecimal accuracyPercentage
    ) {
    }
}
