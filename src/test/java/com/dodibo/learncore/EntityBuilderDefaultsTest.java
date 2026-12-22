package com.dodibo.learncore;

import com.dodibo.learncore.elearningcore.ai.UserQuestionStatistics;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.session.QuizSession;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.subscription.SubscriptionType;
import com.dodibo.learncore.tenant.Tenant;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lombok's @Builder ignores field initializers unless the field has @Builder.Default.
 * These tests pin the defaults that registration, session start etc. rely on.
 */
class EntityBuilderDefaultsTest {

    @Test
    void studentBuiltLikeRegistrationIsFreeLevelOne() {
        Student student = Student.builder().email("s@test.local").username("s").build();

        // Regression: was null, so LessonPathServiceImpl's "== FREE" check let new students open premium lessons
        assertThat(student.getSubscriptionType()).isEqualTo(SubscriptionType.FREE);
        assertThat(student.getLevel()).isEqualTo(1);
        assertThat(student.getXp()).isZero();
        assertThat(student.getStreakDays()).isZero();
    }

    @Test
    void quizSessionCountersStartAtZero() {
        QuizSession session = QuizSession.builder().build();

        // Regression: were null while the columns are NOT NULL, so starting a session failed on insert
        assertThat(session.getTotalQuestions()).isZero();
        assertThat(session.getCorrectAnswers()).isZero();
        assertThat(session.getXpEarned()).isZero();
        assertThat(session.getStartedAt()).isNotNull();
    }

    @Test
    void tenantIsActiveByDefault() {
        assertThat(Tenant.builder().build().isActive()).isTrue();
    }

    @Test
    void lessonIsNotPremiumByDefault() {
        assertThat(Lesson.builder().build().getIsPremium()).isFalse();
    }

    @Test
    void questionStatisticsStartWithSm2Defaults() {
        UserQuestionStatistics stats = UserQuestionStatistics.builder().build();

        assertThat(stats.getAttempts()).isZero();
        assertThat(stats.getCorrectAttempts()).isZero();
        assertThat(stats.getMasteryScore()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(stats.getSm2Interval()).isEqualTo(1);
        assertThat(stats.getSm2Easiness()).isEqualByComparingTo("2.50");
        assertThat(stats.getSm2Repetitions()).isZero();
        assertThat(stats.getCreatedAt()).isNotNull();
    }
}
