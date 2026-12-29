package com.dodibo.learncore.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Each message starts at its hour, then runs again every 15 minutes for a while: this catches up after a
 * restart, a Firebase outage or a quiz published late. Nobody is notified twice.
 * The hours are those of the server's time zone, like the dates of the quizzes.
 */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "application.notifications.scheduled", matchIfMissing = true)
public class NotificationScheduler {

    private final NotificationService notificationService;

    /** From 18:00 to 20:45. */
    @Scheduled(cron = "0 0/15 18-20 * * *")
    public void remindOfDailyQuiz() {
        notificationService.remindOfDailyQuiz();
    }

    /** From 9:00 to 20:45. */
    @Scheduled(cron = "0 0/15 9-20 * * *")
    public void announceExam() {
        notificationService.announceExam();
    }

    /** From 9:00 to 20:45. */
    @Scheduled(cron = "0 0/15 9-20 * * *")
    public void announceResults() {
        notificationService.announceResults();
    }
}
