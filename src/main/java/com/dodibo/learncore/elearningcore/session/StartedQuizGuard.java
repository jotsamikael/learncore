package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizRepository;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refuses to change a daily or weekly quiz once a student has started it: students ranked together must
 * get the same questions.
 * <p>
 * The quiz row is locked first, and starting a quiz locks it too, so a student cannot start between the
 * check and the change. The caller's transaction must be READ_COMMITTED: with MySQL's default, a request
 * that waited for the lock would still see the data from before its wait.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class StartedQuizGuard {

    private final QuizSessionRepository quizSessionRepository;
    private final DailyQuizRepository dailyQuizRepository;
    private final WeeklyQuizRepository weeklyQuizRepository;

    public void requireNotStarted(DailyQuiz quiz) {
        dailyQuizRepository.lockRow(quiz.getId());
        if (quizSessionRepository.existsByDailyQuiz_Id(quiz.getId())) {
            throw new OperationNotPermittedException(
                    "A student has already started this daily quiz: its questions and date can no longer change");
        }
    }

    public void requireNotStarted(WeeklyQuiz quiz) {
        weeklyQuizRepository.lockRow(quiz.getId());
        if (quizSessionRepository.existsByWeeklyQuiz_Id(quiz.getId())) {
            throw new OperationNotPermittedException(
                    "A student has already started this weekly quiz: its questions and date can no longer change");
        }
    }
}
