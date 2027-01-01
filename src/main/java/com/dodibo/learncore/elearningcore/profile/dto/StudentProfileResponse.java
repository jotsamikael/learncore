package com.dodibo.learncore.elearningcore.profile.dto;

import com.dodibo.learncore.student.dto.NotificationChoices;
import com.dodibo.learncore.subscription.SubscriptionType;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything the profile screen shows, in one call.
 *
 * @param sessionsToday quizzes finished today, of any type
 * @param studySeconds  time spent on quizzes and mini-games since the beginning; reading lessons is not timed
 * @param bestCategory  null until enough questions of one subject are answered
 * @param mastery       the subjects with at least one answered question, best first
 */
public record StudentProfileResponse(
        String username,
        String avatarUrl,
        int xp,
        int level,
        int xpToNextLevel,
        int streakDays,
        long sessionsToday,
        long studySeconds,
        Mastery bestCategory,
        List<Mastery> mastery,
        SubscriptionType subscriptionType,
        NotificationChoices notifications
) {

    /**
     * @param percentage        questions whose last answer was right, out of those answered
     * @param answeredQuestions different questions answered
     */
    public record Mastery(String categoryUuid, String categoryName, BigDecimal percentage, long answeredQuestions) {

        public static Mastery of(CategoryMastery category) {
            return new Mastery(category.categoryUuid(), category.categoryName().strip(), category.percentage(),
                    category.answered());
        }
    }
}
