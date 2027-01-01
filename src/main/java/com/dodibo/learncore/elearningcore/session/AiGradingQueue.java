package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.grading.ai.AiGrader;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends the waiting answers to the AI in the background, a few at a time: right after a submission, then
 * every minute for those left by a failure or a restart. The database remembers what is waiting, so
 * nothing is lost when the app stops.
 */
@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "application.grading.automatic", matchIfMissing = true)
public class AiGradingQueue {

    /** Mostly waiting for the network, so it costs the server very little. */
    private static final int ANSWERS_AT_ONCE = 8;
    private static final int ANSWERS_PER_MINUTE = 500;

    private final AiAnswerGradingService aiAnswerGradingService;
    private final QuizSessionAnswerRepository quizSessionAnswerRepository;
    private final AiGrader aiGrader;
    private final Clock clock;

    private final ExecutorService workers = Executors.newFixedThreadPool(ANSWERS_AT_ONCE);
    /** Queued or being graded: the same answer is never paid for twice. */
    private final Set<Long> queued = ConcurrentHashMap.newKeySet();

    /** Only after the commit: before it, the answers cannot be seen by another thread. */
    @TransactionalEventListener
    public void onSubmission(AnswersToGrade event) {
        enqueue(event.answerIds());
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 60_000)
    public void resume() {
        if (aiGrader.isConfigured()) {
            enqueue(quizSessionAnswerRepository.findIdsToGrade(
                    LocalDateTime.now(clock), Limit.of(ANSWERS_PER_MINUTE)));
        }
    }

    private void enqueue(List<Long> answerIds) {
        if (!aiGrader.isConfigured()) {
            return;
        }
        for (Long id : answerIds) {
            if (queued.add(id)) {
                workers.execute(() -> grade(id));
            }
        }
    }

    private void grade(Long answerId) {
        try {
            aiAnswerGradingService.grade(answerId);
        } catch (RuntimeException exception) {
            log.error("Answer {} could not be graded; it is tried again within a minute", answerId, exception);
        } finally {
            queued.remove(answerId);
        }
    }

    @PreDestroy
    void stop() {
        workers.shutdownNow();
    }
}
