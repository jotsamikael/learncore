package com.dodibo.learncore.notification;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.Duration;

/** What students are told, and how long a phone that is switched off can still receive it. */
@Getter
@RequiredArgsConstructor
public enum NotificationType {
    DAILY_QUIZ_REMINDER(
            "Ton test du jour t'attend", "Il te reste jusqu'à minuit pour le faire.", Duration.ofHours(3)),
    WEEKLY_QUIZ_OPENING(
            "L'examen de la semaine est ouvert", "Tu as 7 jours pour le passer.", Duration.ofDays(1)),
    RESULTS_AVAILABLE(
            "La correction de l'examen est disponible", "Découvre tes réponses et les explications.", Duration.ofDays(2));

    private final String title;
    private final String body;
    private final Duration timeToLive;
}
