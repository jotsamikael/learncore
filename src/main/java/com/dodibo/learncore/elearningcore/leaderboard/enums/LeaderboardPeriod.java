package com.dodibo.learncore.elearningcore.leaderboard.enums;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Calendar periods: everyone starts again from 0 at midnight, on Monday, or on the 1st. */
public enum LeaderboardPeriod {
    DAY,
    WEEK,
    MONTH,
    ALL;

    public LocalDate firstDay(LocalDate today) {
        return switch (this) {
            case DAY -> today;
            case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> today.withDayOfMonth(1);
            case ALL -> LocalDate.EPOCH;
        };
    }
}
