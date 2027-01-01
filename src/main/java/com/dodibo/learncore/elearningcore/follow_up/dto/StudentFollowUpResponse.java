package com.dodibo.learncore.elearningcore.follow_up.dto;

import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/** @param summary number of students in each status, whatever the filter */
public record StudentFollowUpResponse(Map<FollowUpStatus, Long> summary, Page<Row> students) {

    /**
     * @param examDate          null when unknown
     * @param daysLeft          0 once the exam has passed; null without a date
     * @param lastActivityAt    last quiz finished or lesson completed; null when there is none
     * @param programmeDaysDone programmes finished in the last 7 days, today included
     * @param officialScore     score of the latest exam taken; null when there is none
     */
    public record Row(
            String uuid, String username, String email, FollowUpStatus status, LocalDate examDate, Long daysLeft,
            LocalDateTime lastActivityAt, long programmeDaysDone, Integer officialScore) {
    }
}
