package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.ai.QuestionStatisticsService;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrader;
import com.dodibo.learncore.elearningcore.grading.ai.AiGradingTask;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Not transactional on purpose: no database connection is held while waiting for the AI. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiAnswerGradingService {

    /** Waits 1, 2, 4... minutes, then an hour each time: about one day of attempts in total. */
    static final int MAX_ATTEMPTS = 30;
    private static final int LONGEST_WAIT_MINUTES = 60;

    private final QuizSessionAnswerRepository quizSessionAnswerRepository;
    private final StudentRepository studentRepository;
    private final QuestionStatisticsService questionStatisticsService;
    private final QuizSessionFinisher quizSessionFinisher;
    private final AiGrader aiGrader;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /** @param task null when the question is no longer a written one */
    private record Work(Long studentId, AiGradingTask task) {
    }

    /** Does nothing if the answer is already graded, deleted, or not due yet. */
    public void grade(Long answerId) {
        Optional<Work> work = transactionTemplate.execute(status -> findWork(answerId));
        if (work.isEmpty()) {
            return;
        }
        Long studentId = work.get().studentId();
        if (work.get().task() == null) {
            log.warn("Answer {} excluded: its question is no longer a written one", answerId);
            save(answerId, studentId, QuizSessionAnswer::exclude);
            return;
        }
        AiGrade result;
        try {
            result = aiGrader.grade(work.get().task());
        } catch (RuntimeException exception) { // even an unexpected one counts: each attempt costs money
            save(answerId, studentId, answer -> postpone(answer, exception));
            return;
        }
        save(answerId, studentId, answer -> {
            answer.applyGrade(result.grade());
            answer.setGradingFeedback(result.feedback());
        });
    }

    private Optional<Work> findWork(Long answerId) {
        return quizSessionAnswerRepository.findById(answerId)
                .filter(answer -> answer.getNextGradingAt() != null
                        && !answer.getNextGradingAt().isAfter(LocalDateTime.now(clock)))
                .map(answer -> {
                    Question question = answer.getQuestion();
                    return new Work(answer.getQuizSession().getUser().getId(),
                            question.getWrittenAnswerConfig() == null
                                    ? null : AiGradingTask.of(question, answer.getAnswerText()));
                });
    }

    private void save(Long answerId, Long studentId, Consumer<QuizSessionAnswer> change) {
        transactionTemplate.executeWithoutResult(status -> {
            // First query on purpose: two answers of the same quiz are saved one after the other,
            // so the second sees the first and finishes the quiz. No student: the account was just deleted.
            Optional<Student> student = studentRepository.findByIdForUpdate(studentId);
            Optional<QuizSessionAnswer> found = quizSessionAnswerRepository.findById(answerId)
                    .filter(QuizSessionAnswer::isWaitingForGrading);
            if (student.isEmpty() || found.isEmpty()) {
                return;
            }
            QuizSessionAnswer answer = found.get();
            change.accept(answer);
            if (!answer.isWaitingForGrading()) {
                QuizSession session = answer.getQuizSession();
                questionStatisticsService.recordAnswers(student.get(), List.of(answer));
                quizSessionFinisher.finishIfCorrected(session, student.get(),
                        quizSessionAnswerRepository.findAllForGrading(session.getId()));
            }
        });
    }

    private void postpone(QuizSessionAnswer answer, RuntimeException exception) {
        int attempts = answer.getGradingAttempts() + 1;
        answer.setGradingAttempts(attempts);
        if (attempts >= MAX_ATTEMPTS) {
            log.error("Answer {} excluded after {} attempts: {}", answer.getId(), attempts, exception.getMessage());
            answer.exclude();
            return;
        }
        long minutes = Math.min(LONGEST_WAIT_MINUTES, 1L << Math.min(attempts - 1, 6));
        answer.waitForGradingUntil(LocalDateTime.now(clock).plusMinutes(minutes));
        log.warn("Answer {} not graded, attempt {}, next one in {} min: {}",
                answer.getId(), attempts, minutes, exception.getMessage());
    }
}
