package com.dodibo.learncore.notification.push;

import com.dodibo.learncore.notification.NotificationType;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.*;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
public class FirebasePushSender implements PushSender, AutoCloseable {

    /** Firebase refuses more messages in one call. */
    private static final int MAX_MESSAGES = 500;

    private final FirebaseApp app;
    private final FirebaseMessaging messaging;
    private final Clock clock;

    public FirebasePushSender(FirebaseApp app, Clock clock) {
        this.app = app;
        this.messaging = FirebaseMessaging.getInstance(app);
        this.clock = clock;
    }

    @Override
    public List<PushOutcome> send(List<PushMessage> messages) {
        List<PushOutcome> outcomes = new ArrayList<>();
        for (int i = 0; i < messages.size(); i += MAX_MESSAGES) {
            outcomes.addAll(sendBatch(messages.subList(i, Math.min(i + MAX_MESSAGES, messages.size()))));
        }
        return outcomes;
    }

    private List<PushOutcome> sendBatch(List<PushMessage> messages) {
        try {
            return messaging.sendEach(messages.stream().map(this::toFirebase).toList())
                    .getResponses().stream()
                    .map(response -> response.isSuccessful() ? PushOutcome.SENT : outcome(response.getException()))
                    .toList();
        } catch (FirebaseMessagingException | RuntimeException exception) {
            log.error("Firebase could not send {} notifications", messages.size(), exception);
            return Collections.nCopies(messages.size(), PushOutcome.UNAVAILABLE);
        }
    }

    Message toFirebase(PushMessage message) {
        NotificationType type = message.type();
        // With the same key, a phone replaces the notification instead of showing it twice
        String key = type + ":" + message.targetUuid();
        return Message.builder()
                .setToken(message.token())
                .setNotification(Notification.builder().setTitle(type.getTitle()).setBody(type.getBody()).build())
                .putData("type", type.name())
                .putData("targetUuid", message.targetUuid())
                .setAndroidConfig(AndroidConfig.builder()
                        .setTtl(type.getTimeToLive().toMillis())
                        .setNotification(AndroidNotification.builder().setTag(key).build())
                        .build())
                .setApnsConfig(ApnsConfig.builder()
                        .putHeader("apns-collapse-id", key)
                        .putHeader("apns-expiration", String.valueOf(
                                clock.instant().plus(type.getTimeToLive()).getEpochSecond()))
                        .setAps(Aps.builder().setSound("default").build())
                        .build())
                .build();
    }

    static PushOutcome outcome(FirebaseMessagingException exception) {
        MessagingErrorCode code = exception.getMessagingErrorCode();
        if (code == MessagingErrorCode.UNREGISTERED) {
            return PushOutcome.PHONE_GONE;
        }
        log.warn("Firebase did not send a notification: {} {}", code, exception.getMessage());
        return code == MessagingErrorCode.INVALID_ARGUMENT || code == MessagingErrorCode.SENDER_ID_MISMATCH
                ? PushOutcome.REFUSED
                : PushOutcome.UNAVAILABLE;
    }

    @Override
    public void close() {
        app.delete();
    }
}
