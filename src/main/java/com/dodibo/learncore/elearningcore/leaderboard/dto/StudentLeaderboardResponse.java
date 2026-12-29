package com.dodibo.learncore.elearningcore.leaderboard.dto;

import com.dodibo.learncore.elearningcore.leaderboard.enums.LeaderboardPeriod;

import java.util.List;

/** Other students see this: never add an email or a real name. */
public record StudentLeaderboardResponse(
        LeaderboardPeriod period,
        List<Entry> top,
        Me me
) {

    /** @param me true on the row of the student who asks */
    public record Entry(long rank, String username, String avatarUrl, long xp, boolean me) {
    }

    /**
     * @param rank         null without any XP in the period
     * @param xpToNextRank XP missing to reach the next student above; null when first or not ranked
     */
    public record Me(Long rank, String username, String avatarUrl, long xp, Long xpToNextRank) {
    }
}
