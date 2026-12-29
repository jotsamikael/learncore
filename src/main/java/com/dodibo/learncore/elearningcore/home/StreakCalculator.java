package com.dodibo.learncore.elearningcore.home;

import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse.Streak;
import com.dodibo.learncore.elearningcore.lesson.UserLessonProgressRepository;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.TreeSet;

/**
 * A day is active when the student finished a quiz with at least one answer, or completed a lesson.
 * <p>
 * Calculated from these activities rather than stored: a stored number would stay too high once the student
 * stops coming, and would miss a quiz finished offline yesterday but received today.
 */
@Component
@RequiredArgsConstructor
public class StreakCalculator {

    private final QuizSessionRepository quizSessionRepository;
    private final UserLessonProgressRepository userLessonProgressRepository;

    public Streak calculate(Long studentId, LocalDate today) {
        TreeSet<LocalDate> activeDates = new TreeSet<>(quizSessionRepository.findActiveDates(studentId));
        activeDates.addAll(userLessonProgressRepository.findActiveDates(studentId));

        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new Streak(consecutiveDays(activeDates, today), List.copyOf(activeDates.subSet(monday, true, today, true)));
    }

    /** Today without activity does not break the streak: the student still has until midnight. */
    static int consecutiveDays(TreeSet<LocalDate> activeDates, LocalDate today) {
        LocalDate day = activeDates.contains(today) ? today : today.minusDays(1);
        int days = 0;
        while (activeDates.contains(day)) {
            days++;
            day = day.minusDays(1);
        }
        return days;
    }
}
