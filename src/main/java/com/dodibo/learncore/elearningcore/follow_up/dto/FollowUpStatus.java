package com.dodibo.learncore.elearningcore.follow_up.dto;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** How a student is doing, those who need a message first. */
public enum FollowUpStatus {
    INACTIVE, BEHIND, ON_TRACK, NO_GOAL;

    public static final int PROGRAMME_DAYS = 7;
    private static final int INACTIVE_AFTER_DAYS = 3;
    private static final int MIN_PROGRAMMES_DONE = 3;

    /**
     * The first rule that fits wins.
     *
     * @param lastSeen       last activity, or registration if later
     * @param firstProgramme null when the student never had one. BEHIND needs 7 full days to be fair.
     * @param programmesDone programmes finished in the last 7 days
     */
    public static FollowUpStatus of(
            LocalDate lastSeen, boolean hasGoal, LocalDate firstProgramme, long programmesDone, LocalDate today) {
        if (ChronoUnit.DAYS.between(lastSeen, today) >= INACTIVE_AFTER_DAYS) {
            return INACTIVE;
        }
        if (!hasGoal) {
            return NO_GOAL;
        }
        boolean fullWeek = firstProgramme != null && !firstProgramme.isAfter(firstDay(today));
        return fullWeek && programmesDone < MIN_PROGRAMMES_DONE ? BEHIND : ON_TRACK;
    }

    /** First of the last 7 days, today included. */
    public static LocalDate firstDay(LocalDate today) {
        return today.minusDays(PROGRAMME_DAYS - 1L);
    }
}
