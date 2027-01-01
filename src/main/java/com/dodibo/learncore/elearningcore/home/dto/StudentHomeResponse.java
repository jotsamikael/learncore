package com.dodibo.learncore.elearningcore.home.dto;

import com.dodibo.learncore.elearningcore.lesson.dto.NextLessonResponse;
import com.dodibo.learncore.elearningcore.programme.dto.ProgrammeSummary;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.weekly_quiz.dto.ExamStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything the home screen shows, in one call.
 *
 * @param todayLesson  null when no lesson is available
 * @param lastActivity null until a first quiz is submitted
 * @param goal         null until the student saves one
 * @param officialScoreDue the exam has passed and the student has not given their score yet
 * @param diagnosticStatus the starting test; null when no question is available for it
 */
public record StudentHomeResponse(
        String username,
        int xp,
        int level,
        Streak streak,
        DailyQuizCard dailyQuiz,
        NextLessonResponse todayLesson,
        WeeklyQuizCard weeklyQuiz,
        LastActivity lastActivity,
        Goal goal,
        boolean officialScoreDue,
        ExamStatus diagnosticStatus,
        ProgrammeSummary programme
) {
    /**
     * @param days        active days in a row, up to today, or up to yesterday if today has no activity yet
     * @param activeDates active days of the current week, from Monday
     */
    public record Streak(int days, List<LocalDate> activeDates) {
    }

    /**
     * @param examDate null when the student does not know it yet
     * @param daysLeft 0 on the day of the exam and after it; null without a date
     */
    public record Goal(LocalDate examDate, Long daysLeft) {
    }

    /** @param sessionUuid null until the student starts the quiz */
    public record DailyQuizCard(boolean available, long questionCount, boolean completed, String sessionUuid) {
    }

    /** When no exam is open, available is false and the rest is null. */
    public record WeeklyQuizCard(
            boolean available, LocalDateTime closesAt, ExamStatus status, String sessionUuid) {
    }

    /**
     * @param label           lesson title or category name; null when the quiz covers several subjects
     * @param scorePercentage null while the status is GRADING
     */
    public record LastActivity(
            String sessionUuid, SessionType sessionType, String label, Integer questionCount,
            SessionStatus status, BigDecimal scorePercentage, LocalDateTime completedAt) {
    }
}
