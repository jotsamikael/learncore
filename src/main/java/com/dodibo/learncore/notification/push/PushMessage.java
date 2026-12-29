package com.dodibo.learncore.notification.push;

import com.dodibo.learncore.notification.NotificationType;

/** One notification for one phone. */
public record PushMessage(String token, NotificationType type, String targetUuid) {
}
