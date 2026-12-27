package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.Question;

/**
 * One way of correcting an answer. To support a new kind of question, add a class that implements
 * this interface: Spring gives it to {@link QuestionGrader}, and nothing else changes.
 */
public interface AnswerGrader {

    boolean supports(Question question);

    /** Never called with a blank answer. */
    Grade grade(Question question, GivenAnswer answer);
}
