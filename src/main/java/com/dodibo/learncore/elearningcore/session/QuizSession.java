package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.common.BaseEntity;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
// One attempt per student at a daily or weekly quiz. NULLs never clash, so training stays unlimited.
@Table(uniqueConstraints = {
        @UniqueConstraint(name = "uk_quiz_session_user_daily", columnNames = {"user_id", "daily_quiz_id"}),
        @UniqueConstraint(name = "uk_quiz_session_user_weekly", columnNames = {"user_id", "weekly_quiz_id"})
})
@EntityListeners(AuditingEntityListener.class)
public class QuizSession extends BaseEntity {
    @Override
    protected String uuidPrefix() {
        return "qs";
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="tenant_id")
    private Tenant tenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="user_id")
    private User user;
    @Enumerated(EnumType.STRING)
    @Column(name = "session_type", nullable = false, length = 20)
    private SessionType sessionType;


    // Foreign Keys / Relationships
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "daily_quiz_id")
    private DailyQuiz dailyQuiz;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "weekly_quiz_id")
    private WeeklyQuiz weeklyQuiz;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private SessionStatus status = SessionStatus.IN_PROGRESS;

    // Timestamps
    @Column(name = "started_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    /** When the student finished, which can be before submittedAt if the phone was offline. */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** When the server received the answers. */
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "client_app_version", length = 30)
    private String clientAppVersion;

    @Column(name = "client_platform", length = 20)
    private String clientPlatform;

    @Column(name = "went_offline", nullable = false)
    private boolean wentOffline;

    // Metrics & Performance
    @Column(name = "total_questions", nullable = false)
    @Builder.Default
    private Integer totalQuestions = 0;

    @Column(name = "correct_answers", nullable = false)
    @Builder.Default
    private Integer correctAnswers = 0;

    @Column(name = "score_percentage", precision = 5, scale = 2)
    private BigDecimal scorePercentage;

    @Column(name = "xp_earned", nullable = false)
    @Builder.Default
    private Integer xpEarned = 0;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

}
