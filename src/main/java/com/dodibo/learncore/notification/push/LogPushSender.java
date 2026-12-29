package com.dodibo.learncore.notification.push;

import lombok.extern.slf4j.Slf4j;

import java.util.List;

/** Used without a Firebase key: writes the notifications in the log instead of sending them. */
@Slf4j
public class LogPushSender implements PushSender {

    @Override
    public List<PushOutcome> send(List<PushMessage> messages) {
        messages.forEach(message -> log.info("Notification not sent (no Firebase key): {} \"{}\" for {}",
                message.type(), message.type().getTitle(), message.targetUuid()));
        return messages.stream().map(message -> PushOutcome.SENT).toList();
    }
}
