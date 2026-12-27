package com.dodibo.learncore.elearningcore.session.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * @param finishedAt      when the student finished, with its time zone ("2026-12-22T10:36:20Z"); now when missing
 * @param durationSeconds time spent on the quiz; counted from the start when missing
 * @param answers         a question left out counts as skipped
 */
public record SubmitQuizRequest(
        Instant finishedAt,
        @Min(value = 0, message = "durationSeconds cannot be negative")
        Integer durationSeconds,
        @Valid Client client,
        @NotNull(message = "answers is mandatory")
        @Size(max = 200, message = "answers is limited to 200 items")
        List<@NotNull(message = "answers cannot contain null") @Valid Answer> answers
) {

    /** Helps to understand a problem reported by a student. Never used for the correction. */
    public record Client(
            @Size(max = 30, message = "appVersion is limited to 30 characters") String appVersion,
            @Size(max = 20, message = "platform is limited to 20 characters") String platform,
            Boolean wentOffline
    ) {
    }

    /** A skipped question has no option and no text. */
    public record Answer(
            @NotBlank(message = "questionUuid is mandatory") String questionUuid,
            Set<String> selectedOptionUuids,
            @Size(max = 10000, message = "answerText is limited to 10000 characters") String answerText,
            @Min(value = 0, message = "timeSpentSeconds cannot be negative") Integer timeSpentSeconds
    ) {
        public Answer {
            selectedOptionUuids = selectedOptionUuids == null ? Set.of() : selectedOptionUuids;
        }
    }
}
