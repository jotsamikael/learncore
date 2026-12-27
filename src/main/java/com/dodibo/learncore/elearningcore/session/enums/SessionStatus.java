package com.dodibo.learncore.elearningcore.session.enums;

/** A session only moves forward: IN_PROGRESS, then GRADING if a correction takes time, then GRADED. */
public enum SessionStatus {
    IN_PROGRESS, GRADING, GRADED
}
