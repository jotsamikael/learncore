package com.dodibo.learncore.elearningcore.leaderboard.dto;

/**
 * The students with more XP than a given amount.
 *
 * @param closestXp the lowest XP among them, null if there are none
 */
public record StudentsAhead(long count, Long closestXp) {
}
