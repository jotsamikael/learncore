package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.ai.QuestionStatisticsService;
import com.dodibo.learncore.elearningcore.grading.GivenAnswer;
import com.dodibo.learncore.elearningcore.grading.Grade;
import com.dodibo.learncore.elearningcore.grading.QuestionGrader;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.elearningcore.session.dto.SubmitQuizRequest;
import com.dodibo.learncore.elearningcore.session.dto.SubmittedQuizResponse;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.xp.XpService;
import com.dodibo.learncore.elearningcore.xp.XpSource;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuizSubmissionServiceImpl implements QuizSubmissionService {

    private static final int XP_PER_CORRECT_ANSWER = 2;
    private static final int XP_DAILY_BONUS = 10;
    private static final int XP_WEEKLY_BONUS = 50;

    private final QuizSessionRepository quizSessionRepository;
    private final QuizSessionAnswerRepository quizSessionAnswerRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final StudentRepository studentRepository;
    private final QuestionGrader questionGrader;
    private final QuestionStatisticsService questionStatisticsService;
    private final XpService xpService;
    private final QuizSessionMapper quizSessionMapper;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    @Transactional
    public SubmittedQuizResponse submit(String sessionUuid, SubmitQuizRequest request) {
        // First query on purpose: a second sending waits here, then finds the session already submitted
        Student student = studentRepository.findByIdForUpdate(tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students can submit a quiz"));
        QuizSession session = quizSessionRepository
                .findByUuidAndUser_IdAndIsDeletedFalse(sessionUuid, student.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quiz session not found: " + sessionUuid));

        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            return quizSessionMapper.toSubmittedResponse(session);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        requireStillAccepted(session, now);
        List<QuizSessionAnswer> answers = quizSessionAnswerRepository.findAllForGrading(session.getId());
        saveSubmission(session, request, now);
        saveAndGradeAnswers(answers, request.answers(), session.getDurationSeconds());
        questionStatisticsService.recordAnswers(student, answers);
        finish(session, student, answers);
        return quizSessionMapper.toSubmittedResponse(session);
    }

    private static void requireStillAccepted(QuizSession session, LocalDateTime now) {
        if (session.getSessionType() == SessionType.WEEKLY
                && !now.isBefore(session.getWeeklyQuiz().submissionDeadline())) {
            throw new OperationNotPermittedException("This exam is closed and no longer accepts answers");
        }
    }

    private void saveSubmission(QuizSession session, SubmitQuizRequest request, LocalDateTime now) {
        session.setSubmittedAt(now);
        session.setCompletedAt(completedAt(request.finishedAt(), session.getStartedAt(), now));
        // The phone cannot have spent more time than what really passed
        int elapsed = secondsBetween(session.getStartedAt(), session.getCompletedAt());
        session.setDurationSeconds(
                request.durationSeconds() == null ? elapsed : Math.min(request.durationSeconds(), elapsed));

        SubmitQuizRequest.Client client = request.client();
        if (client != null) {
            session.setClientAppVersion(client.appVersion());
            session.setClientPlatform(client.platform());
            session.setWentOffline(Boolean.TRUE.equals(client.wentOffline()));
        }
    }

    /** The phone's clock can be wrong, so its time is kept between the start and now. */
    private LocalDateTime completedAt(Instant finishedAt, LocalDateTime startedAt, LocalDateTime now) {
        if (finishedAt == null || finishedAt.isAfter(clock.instant())) {
            return now;
        }
        if (finishedAt.isBefore(startedAt.atZone(clock.getZone()).toInstant())) {
            return startedAt;
        }
        return LocalDateTime.ofInstant(finishedAt, clock.getZone());
    }

    private static int secondsBetween(LocalDateTime start, LocalDateTime end) {
        return Math.toIntExact(Math.clamp(Duration.between(start, end).toSeconds(), 0L, Integer.MAX_VALUE));
    }

    private void saveAndGradeAnswers(
            List<QuizSessionAnswer> answers, List<SubmitQuizRequest.Answer> givenAnswers, int sessionSeconds) {
        Map<String, SubmitQuizRequest.Answer> givenByQuestion = byQuestion(givenAnswers, answers);
        // Options deleted since the start are loaded too: the student may have chosen one
        Map<Long, List<QuestionOption>> options = questionOptionRepository
                .findByQuestion_IdIn(answers.stream().map(answer -> answer.getQuestion().getId()).toList())
                .stream()
                .collect(Collectors.groupingBy(option -> option.getQuestion().getId()));

        for (QuizSessionAnswer answer : answers) {
            List<QuestionOption> questionOptions = options.getOrDefault(answer.getQuestion().getId(), List.of());
            SubmitQuizRequest.Answer given = givenByQuestion.get(answer.getQuestion().getUuid());
            if (given != null) {
                answer.setSelectedOptions(findSelected(given, questionOptions));
                answer.setAnswerText(given.answerText());
                answer.setTimeSpentSeconds(given.timeSpentSeconds() == null
                        ? null : Math.min(given.timeSpentSeconds(), sessionSeconds));
            }
            questionGrader.grade(answer.getQuestion(), toGivenAnswer(answer, questionOptions))
                    .ifPresent(answer::applyGrade);
        }
    }

    private static Map<String, SubmitQuizRequest.Answer> byQuestion(
            List<SubmitQuizRequest.Answer> givenAnswers, List<QuizSessionAnswer> answers) {
        Set<String> drawn = answers.stream()
                .map(answer -> answer.getQuestion().getUuid())
                .collect(Collectors.toSet());
        Map<String, SubmitQuizRequest.Answer> byQuestion = new HashMap<>();
        for (SubmitQuizRequest.Answer given : givenAnswers) {
            if (!drawn.contains(given.questionUuid())) {
                throw new OperationNotPermittedException("Question not in this quiz: " + given.questionUuid());
            }
            if (byQuestion.put(given.questionUuid(), given) != null) {
                throw new OperationNotPermittedException("Question answered twice: " + given.questionUuid());
            }
        }
        return byQuestion;
    }

    private static Set<QuestionOption> findSelected(
            SubmitQuizRequest.Answer given, List<QuestionOption> questionOptions) {
        Set<QuestionOption> selected = questionOptions.stream()
                .filter(option -> given.selectedOptionUuids().contains(option.getUuid()))
                .collect(Collectors.toSet());
        if (selected.size() != given.selectedOptionUuids().size()) {
            throw new OperationNotPermittedException("Unknown option for question " + given.questionUuid());
        }
        return selected;
    }

    private static GivenAnswer toGivenAnswer(QuizSessionAnswer answer, List<QuestionOption> questionOptions) {
        return new GivenAnswer(
                answer.getSelectedOptions().stream().map(QuestionOption::getId).collect(Collectors.toSet()),
                questionOptions.stream()
                        .filter(option -> option.isCorrect() && !option.isDeleted())
                        .map(QuestionOption::getId)
                        .collect(Collectors.toSet()),
                answer.getAnswerText());
    }

    /** The score and the XP are given only once every answer is corrected. */
    private void finish(QuizSession session, Student student, List<QuizSessionAnswer> answers) {
        if (!answers.stream().allMatch(QuizSessionAnswer::isGraded)) {
            session.setStatus(SessionStatus.GRADING);
            return;
        }
        int correct = (int) answers.stream().filter(QuizSessionAnswer::getCorrect).count();
        int xp = correct * XP_PER_CORRECT_ANSWER;
        if (answers.stream().anyMatch(QuizSessionAnswer::isAnswered)) { // an empty quiz earns no bonus
            xp += bonus(session.getSessionType());
        }
        session.setStatus(SessionStatus.GRADED);
        session.setCorrectAnswers(correct);
        session.setScorePercentage(percentage(answers));
        session.setXpEarned(xp);
        xpService.award(student, xp, XpSource.QUIZ_SESSION, session.getUuid());
    }

    private static int bonus(SessionType type) {
        return switch (type) {
            case DAILY -> XP_DAILY_BONUS;
            case WEEKLY -> XP_WEEKLY_BONUS;
            case TRAINING, LESSON -> 0;
        };
    }

    /** Based on points, because a written question can be worth more than one. */
    private static BigDecimal percentage(List<QuizSessionAnswer> answers) {
        BigDecimal score = answers.stream().map(QuizSessionAnswer::getScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal max = answers.stream().map(QuizSessionAnswer::getMaxScore).reduce(BigDecimal.ZERO, BigDecimal::add);
        return max.signum() == 0
                ? BigDecimal.ZERO
                : score.multiply(BigDecimal.valueOf(100)).divide(max, 2, RoundingMode.HALF_UP);
    }
}
