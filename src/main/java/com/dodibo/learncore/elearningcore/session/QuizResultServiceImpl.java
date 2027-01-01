package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.bookmark.BookmarkRepository;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse;
import com.dodibo.learncore.elearningcore.session.dto.QuizReviewResponse;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuizResultServiceImpl implements QuizResultService {

    private final QuizSessionRepository quizSessionRepository;
    private final QuizSessionAnswerRepository quizSessionAnswerRepository;
    private final QuestionOptionRepository questionOptionRepository;
    private final BookmarkRepository bookmarkRepository;
    private final QuizSessionMapper quizSessionMapper;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    public QuizResultResponse getResult(String sessionUuid) {
        QuizSession session = requireSubmittedSession(sessionUuid);
        boolean graded = session.getStatus() == SessionStatus.GRADED;
        boolean ranked = session.getDailyQuiz() != null || session.getWeeklyQuiz() != null;

        Long rank = null;
        Long participants = null;
        if (ranked) {
            Long dailyId = session.getDailyQuiz() == null ? null : session.getDailyQuiz().getId();
            Long weeklyId = session.getWeeklyQuiz() == null ? null : session.getWeeklyQuiz().getId();
            participants = quizSessionRepository.countGraded(dailyId, weeklyId);
            if (graded && session.getScorePercentage() != null) {
                rank = 1 + quizSessionRepository.countBetterScores(dailyId, weeklyId, session.getScorePercentage());
            }
        }
        return quizSessionMapper.toResultResponse(session, rank, participants, reviewAvailableAt(session),
                graded ? quizSessionAnswerRepository.countByCategory(session.getId()) : List.of());
    }

    @Override
    public QuizReviewResponse getReview(String sessionUuid) {
        QuizSession session = requireSubmittedSession(sessionUuid);
        LocalDateTime availableAt = reviewAvailableAt(session);
        if (availableAt != null && LocalDateTime.now(clock).isBefore(availableAt)) {
            throw new OperationNotPermittedException("The review of this exam opens on " + availableAt);
        }

        List<QuizSessionAnswer> answers = quizSessionAnswerRepository.findAllForReview(session.getId());
        List<Long> questionIds = answers.stream().map(answer -> answer.getQuestion().getId()).toList();
        // Deleted options are loaded too: the student may have chosen one
        Map<Long, List<QuestionOption>> options = questionOptionRepository.findByQuestion_IdIn(questionIds).stream()
                .sorted(Comparator.comparing(QuestionOption::getId))
                .collect(Collectors.groupingBy(option -> option.getQuestion().getId()));
        Map<Long, String> bookmarks = bookmarkRepository
                .findByUser_IdAndQuestion_IdIn(session.getUser().getId(), questionIds).stream()
                .collect(Collectors.toMap(bookmark -> bookmark.getQuestion().getId(), Bookmark::getUuid));
        return quizSessionMapper.toReviewResponse(session, answers, options, bookmarks);
    }

    private QuizSession requireSubmittedSession(String sessionUuid) {
        QuizSession session = quizSessionRepository
                .findByUuidAndUser_IdAndIsDeletedFalse(sessionUuid, tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quiz session not found: " + sessionUuid));
        if (session.getStatus() == SessionStatus.IN_PROGRESS) {
            throw new OperationNotPermittedException("This quiz has not been submitted yet");
        }
        return session;
    }

    /** Waits for the last late submissions, not only for the exam to close. */
    private static LocalDateTime reviewAvailableAt(QuizSession session) {
        return session.getSessionType() == SessionType.WEEKLY ? session.getWeeklyQuiz().submissionDeadline() : null;
    }
}
