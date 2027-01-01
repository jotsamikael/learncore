package com.dodibo.learncore.elearningcore.grading.ai;

/** The AI could not be reached, or its reply cannot be trusted. */
public class AiGradingException extends RuntimeException {

    public AiGradingException(String message) {
        super(message);
    }

    public AiGradingException(String message, Throwable cause) {
        super(message, cause);
    }
}
