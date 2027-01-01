package com.dodibo.learncore.elearningcore.grading.ai;

/**
 * Has an AI correct a written answer. To change provider, write another implementation and return it from
 * {@link AiGradingConfig}: nothing else changes.
 */
public interface AiGrader {

    /** False without an API key: the answers then wait. */
    boolean isConfigured();

    /**
     * Can take a minute: never call it inside a transaction.
     *
     * @throws AiGradingException when there is no reliable grade; the answer must be tried again later
     */
    AiGrade grade(AiGradingTask task);
}
