package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.grading.Grade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrader;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** With the queue on, as in production. */
@TestPropertySource(properties = "application.grading.automatic=true")
class AiGradingQueueTest extends QuizTestSupport {

    @Autowired AiGradingQueue queue;
    @MockitoBean AiGrader aiGrader;

    @Test
    void gradesByItselfAfterTheSubmissionAndCatchesUpOnceThereIsAKey() throws Exception {
        when(aiGrader.grade(any())).thenReturn(new AiGrade(Grade.allOrNothing(true, BigDecimal.ONE), "ok"));
        Question essay = written("reference", 1, GradingStrategy.RUBRIC);

        when(aiGrader.isConfigured()).thenReturn(false);
        String waiting = submitExam(essay);
        queue.resume();
        assertThat(statusOf(waiting)).isEqualTo(SessionStatus.GRADING);
        verify(aiGrader, never()).grade(any());

        when(aiGrader.isConfigured()).thenReturn(true);
        queue.resume();
        assertGraded(waiting);

        student = newStudent(tenant);
        String uuid = uuidOf(start("\"sessionType\":\"WEEKLY\""));
        submit(uuid, text(essay, "essay")).andExpect(status().isAccepted());
        assertGraded(uuid);
        verify(aiGrader, times(2)).grade(any());
    }

    private String submitExam(Question essay) throws Exception {
        newWeeklyQuiz(MONDAY, essay);
        String uuid = uuidOf(start("\"sessionType\":\"WEEKLY\""));
        submit(uuid, text(essay, "essay")).andExpect(status().isAccepted());
        return uuid;
    }

    private void assertGraded(String uuid) throws InterruptedException {
        Instant limit = Instant.now().plus(Duration.ofSeconds(8)); // before the first scheduled run
        while (statusOf(uuid) != SessionStatus.GRADED && Instant.now().isBefore(limit)) {
            Thread.sleep(50);
        }
        assertThat(statusOf(uuid)).isEqualTo(SessionStatus.GRADED);
    }

    private SessionStatus statusOf(String uuid) {
        return sessionRepository.findByUuidAndUser_IdAndIsDeletedFalse(uuid, student.getId())
                .orElseThrow().getStatus();
    }
}
