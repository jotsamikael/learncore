package com.dodibo.learncore.elearningcore.ai;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_question_stats",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_user_question_tenant",
                        columnNames = {"tenant_id", "user_id", "question_id"}
                )
        },
        indexes = {
                @Index(name = "idx_uqs_tenant", columnList = "tenant_id"),
                @Index(name = "idx_uqs_review", columnList = "tenant_id, user_id, next_review_at"),
                @Index(name = "idx_uqs_mastery", columnList = "tenant_id, user_id, mastery_score")
        }
)
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserQuestionStatistics {

    @Id
    @GeneratedValue
    private Long id;

    @Version
    private Long version;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "attempts", nullable = false)
    @Builder.Default
    private Integer attempts = 0;

    @Column(name = "correct_attempts", nullable = false)
    @Builder.Default
    private Integer correctAttempts = 0;

    @Column(name = "average_time_sec", precision = 6, scale = 2)
    private BigDecimal averageTimeSec;

    @Column(name = "mastery_score", precision = 5, scale = 4)
    @Builder.Default
    private BigDecimal masteryScore = new BigDecimal("0.0000");

    @Column(name = "next_review_at")
    private LocalDateTime nextReviewAt;

    @Column(name = "sm2_interval")
    @Builder.Default
    private Integer sm2Interval = 1;

    @Column(name = "sm2_easiness", precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal sm2Easiness = new BigDecimal("2.50");

    @Column(name = "sm2_repetitions")
    @Builder.Default
    private Integer sm2Repetitions = 0;

    @Column(name = "last_attempted_at")
    private LocalDateTime lastAttemptedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    private static final BigDecimal MIN_EASINESS = new BigDecimal("1.30");
    private static final BigDecimal MAX_EASINESS = new BigDecimal("2.50");
    private static final int MAX_INTERVAL_DAYS = 365;
    private static final int MAX_TIME_SECONDS = 9999; // what average_time_sec can hold

    /**
     * Counts one more answer and plans the next review with the SM-2 method: each right answer in a row
     * pushes the review further away (1 day, 6 days, then multiplied by the easiness), and a wrong one
     * starts again from the beginning. sm2Repetitions = 0 therefore means "last answer wrong".
     *
     * @param seconds time spent on the question, or null when unknown
     */
    public void recordAnswer(boolean correct, Integer seconds, LocalDateTime now) {
        if (seconds != null) {
            BigDecimal time = BigDecimal.valueOf(Math.min(seconds, MAX_TIME_SECONDS));
            averageTimeSec = averageTimeSec == null ? time
                    : averageTimeSec.multiply(BigDecimal.valueOf(attempts)).add(time)
                            .divide(BigDecimal.valueOf(attempts + 1L), 2, RoundingMode.HALF_UP);
        }
        attempts++;
        if (correct) {
            correctAttempts++;
            sm2Repetitions++;
            sm2Interval = switch (sm2Repetitions) {
                case 1 -> 1;
                case 2 -> 6;
                default -> Math.min(MAX_INTERVAL_DAYS, sm2Easiness.multiply(BigDecimal.valueOf(sm2Interval))
                        .setScale(0, RoundingMode.HALF_UP).intValue());
            };
            sm2Easiness = sm2Easiness.add(new BigDecimal("0.10")).min(MAX_EASINESS);
        } else {
            sm2Repetitions = 0;
            sm2Interval = 1;
            sm2Easiness = sm2Easiness.subtract(new BigDecimal("0.32")).max(MIN_EASINESS);
        }
        masteryScore = BigDecimal.valueOf(correctAttempts)
                .divide(BigDecimal.valueOf(attempts), 4, RoundingMode.HALF_UP);
        lastAttemptedAt = now;
        nextReviewAt = now.plusDays(sm2Interval);
    }

    @PrePersist
    @PreUpdate
    public void updateTimestamp() {
        this.updatedAt = LocalDateTime.now();
    }
}
