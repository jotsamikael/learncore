package com.dodibo.learncore.student.dto;

import com.dodibo.learncore.student.Student;
import jakarta.validation.constraints.NotNull;

/**
 * The notifications a student wants. All three are required, because the request replaces the saved choices.
 *
 * @param dailyQuizReminder "Rappel du test du jour"
 * @param weeklyQuizOpening "Ouverture de l'examen"
 * @param resultsAvailable  "Résultats disponibles"
 */
public record NotificationChoices(
        @NotNull Boolean dailyQuizReminder,
        @NotNull Boolean weeklyQuizOpening,
        @NotNull Boolean resultsAvailable
) {

    public static NotificationChoices of(Student student) {
        return new NotificationChoices(
                student.isDailyQuizReminder(), student.isWeeklyQuizOpening(), student.isResultsAvailable());
    }
}
