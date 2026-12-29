package com.dodibo.learncore.elearningcore.weekly_quiz;

import com.dodibo.learncore.common.BaseEntity;
import com.dodibo.learncore.tenant.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_weekly_quiz_tenant_week", columnNames = {"tenant_id", "week_start"}))
@EntityListeners(AuditingEntityListener.class)
public class WeeklyQuiz extends BaseEntity {
    @Override
    protected String uuidPrefix() {
        return "wq";
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(name = "duration_minutes", nullable = false)
    @Builder.Default
    private Integer durationMinutes = 40;

    /** An exam is open for 7 days: any exam that started on this date or later has not closed yet. */
    public static LocalDate oldestOpenWeekStart(LocalDate today) {
        return today.minusDays(6);
    }

    /** Exams that started on this date or later still accept answers, late ones included: keep their answers secret. */
    public static LocalDate oldestSecretWeekStart(LocalDate today) {
        return today.minusDays(7);
    }

    /** The exam whose answers can be reviewed from this day on: see submissionDeadline. */
    public static LocalDate weekStartReviewableSince(LocalDate day) {
        return day.minusDays(8);
    }

    public LocalDateTime closesAt() {
        return weekStart.plusDays(7).atStartOfDay();
    }

    /** One day after the exam closes, for students who finished in time but were offline. */
    public LocalDateTime submissionDeadline() {
        return closesAt().plusDays(1);
    }
}
