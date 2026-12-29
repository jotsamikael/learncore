package com.dodibo.learncore.elearningcore.lesson.dto;

import java.util.function.BooleanSupplier;

public enum LessonPathStatus {
    COMPLETED,
    AVAILABLE,
    LOCKED;

    /** @param previousCompleted only asked when needed; true when there is no previous lesson */
    public static LessonPathStatus of(boolean completed, boolean needsSubscription, BooleanSupplier previousCompleted) {
        if (completed) {
            return COMPLETED;
        }
        return !needsSubscription && previousCompleted.getAsBoolean() ? AVAILABLE : LOCKED;
    }
}
