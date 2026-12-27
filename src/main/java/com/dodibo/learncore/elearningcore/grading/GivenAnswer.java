package com.dodibo.learncore.elearningcore.grading;

import org.springframework.util.StringUtils;

import java.util.Set;

/**
 * What a grader needs to correct one question.
 *
 * @param selectedOptionIds the options the student chose
 * @param correctOptionIds  the right options of the question
 * @param text              the student's written answer
 */
public record GivenAnswer(Set<Long> selectedOptionIds, Set<Long> correctOptionIds, String text) {

    public boolean isBlank() {
        return selectedOptionIds.isEmpty() && !StringUtils.hasText(text);
    }
}
