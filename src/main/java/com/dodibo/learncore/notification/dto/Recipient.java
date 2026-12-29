package com.dodibo.learncore.notification.dto;

/** @param targetUuid what the app opens when the student taps the notification */
public record Recipient(Long studentId, String targetUuid) {
}
