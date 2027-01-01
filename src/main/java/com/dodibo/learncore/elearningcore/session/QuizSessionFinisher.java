package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.xp.XpService;
import com.dodibo.learncore.elearningcore.xp.XpSource;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.function.Function;

/** Gives a quiz its score and its XP, once every answer is corrected. */
@Component
@RequiredArgsConstructor
public class QuizSessionFinisher {

    private static final int XP_PER_CORRECT_ANSWER = 2;
    private static final int XP_DAILY_BONUS = 10;
    private static final int XP_WEEKLY_BONUS = 50;

    private final XpService xpService;

    /**
     * MANDATORY: the caller's transaction must also hold the lock on the student (findByIdForUpdate).
     *
     * @param answers all the answers of the session
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void finishIfCorrected(QuizSession session, Student student, List<QuizSessionAnswer> answers) {
        if (answers.stream().anyMatch(QuizSessionAnswer::isWaitingForGrading)) {
            session.setStatus(SessionStatus.GRADING);
            return;
        }
        List<QuizSessionAnswer> graded = answers.stream().filter(QuizSessionAnswer::isGraded).toList();
        int correct = (int) graded.stream().filter(QuizSessionAnswer::getCorrect).count();
        int xp = correct * XP_PER_CORRECT_ANSWER;
        if (answers.stream().anyMatch(QuizSessionAnswer::isAnswered)) { // an empty quiz earns no bonus
            xp += bonus(session.getSessionType());
        }
        session.setStatus(SessionStatus.GRADED);
        session.setCorrectAnswers(correct);
        // Without any graded answer there is no score: 0 would punish the student for our failure
        session.setScorePercentage(graded.isEmpty() && !answers.isEmpty() ? null : percentage(graded));
        session.setXpEarned(xp);
        xpService.award(student, xp, XpSource.QUIZ_SESSION, session.getUuid());
    }

    private static int bonus(SessionType type) {
        return switch (type) {
            case DAILY -> XP_DAILY_BONUS;
            case WEEKLY -> XP_WEEKLY_BONUS;
            case TRAINING, LESSON, DIAGNOSTIC -> 0;
        };
    }

    /** Based on points, because a written question can be worth more than one. */
    private static BigDecimal percentage(List<QuizSessionAnswer> graded) {
        BigDecimal score = sum(graded, QuizSessionAnswer::getScore);
        BigDecimal max = sum(graded, QuizSessionAnswer::getMaxScore);
        return max.signum() == 0
                ? BigDecimal.ZERO
                : score.multiply(BigDecimal.valueOf(100)).divide(max, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal sum(List<QuizSessionAnswer> answers, Function<QuizSessionAnswer, BigDecimal> points) {
        return answers.stream().map(points).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
