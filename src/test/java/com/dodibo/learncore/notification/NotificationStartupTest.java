package com.dodibo.learncore.notification;

import com.dodibo.learncore.notification.push.LogPushSender;
import com.dodibo.learncore.notification.push.PushConfig;
import com.dodibo.learncore.notification.push.PushSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.config.CronTask;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The app as it starts on a computer without a Firebase key, with the schedule on. */
@SpringBootTest(properties = "application.notifications.scheduled=true")
@ActiveProfiles("test")
class NotificationStartupTest {

    @Autowired ScheduledAnnotationBeanPostProcessor schedule;
    @Autowired PushSender pushSender;

    @Test
    void schedulesTheThreeMessages() {
        assertThat(schedule.getScheduledTasks())
                .extracting(task -> ((CronTask) task.getTask()).getExpression())
                .containsExactlyInAnyOrder("0 0/15 18-20 * * *", "0 0/15 9-20 * * *", "0 0/15 9-20 * * *");
    }

    @Test
    void withoutAKeyNotificationsGoToTheLogExceptInProduction() throws Exception {
        assertThat(pushSender).isInstanceOf(LogPushSender.class);
        PushConfig config = new PushConfig();
        assertThat(config.pushSender("missing.json", false, Clock.systemUTC())).isInstanceOf(LogPushSender.class);
        assertThatThrownBy(() -> config.pushSender("missing.json", true, Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("missing.json");
    }
}
