package com.dodibo.learncore.elearningcore.programme.enums;

public enum ProgrammeItemType {
    /** Questions whose review day has come. */
    REVIEW(ProgrammeReason.DUE),
    /** Questions on the student's weakest competency or subject. */
    COMPETENCY(ProgrammeReason.WEAKEST),
    LESSON(null),
    DAILY_QUIZ(null);

    private final ProgrammeReason reason;

    ProgrammeItemType(ProgrammeReason reason) {
        this.reason = reason;
    }

    /** Null when there is nothing to explain. */
    public ProgrammeReason reason() {
        return reason;
    }
}
