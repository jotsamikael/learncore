package com.dodibo.learncore.elearningcore.session.enums;

public enum SessionType {
    TRAINING, DAILY, WEEKLY, LESSON,
    /** The starting test: a few questions of each subject, once per student. */
    DIAGNOSTIC;

    /** The phone gets the right answers with the questions, except when it could be used to cheat. */
    public boolean sendsAnswers() {
        return this != WEEKLY && this != DIAGNOSTIC;
    }
}
