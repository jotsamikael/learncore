package com.dodibo.learncore.elearningcore.programme.dto;

import com.dodibo.learncore.elearningcore.programme.enums.ProgrammeItemType;
import com.dodibo.learncore.elearningcore.programme.enums.ProgrammeReason;

import java.time.LocalDate;
import java.util.List;

/**
 * @param daysLeft         null without an exam date
 * @param remainingMinutes time of the steps not done yet
 */
public record DailyProgrammeResponse(
        LocalDate date, Long daysLeft, Integer targetScore, int remainingMinutes, List<Item> items) {

    /**
     * @param title         name of the competency, subject or lesson; otherwise null
     * @param questionCount null for a lesson
     * @param reason        null for a lesson and the daily quiz
     * @param targetUuid    the competency, subject or lesson; otherwise null
     */
    public record Item(
            String uuid, ProgrammeItemType type, String title, Integer questionCount, int minutes,
            ProgrammeReason reason, String targetUuid, boolean done) {
    }
}
