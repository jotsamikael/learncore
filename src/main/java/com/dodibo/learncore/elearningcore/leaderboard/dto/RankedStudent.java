package com.dodibo.learncore.elearningcore.leaderboard.dto;

/** One student's XP in a period, calculated by the database. */
public record RankedStudent(Long studentId, String username, String avatarUrl, long xp) {
}
