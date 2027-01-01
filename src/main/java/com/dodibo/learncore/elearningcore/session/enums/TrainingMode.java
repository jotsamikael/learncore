package com.dodibo.learncore.elearningcore.session.enums;

/** Where the questions of a training session come from. */
public enum TrainingMode {
    RANDOM, MISTAKES, BOOKMARKS,
    /** Questions already answered whose review day has come. */
    REVIEW
}
