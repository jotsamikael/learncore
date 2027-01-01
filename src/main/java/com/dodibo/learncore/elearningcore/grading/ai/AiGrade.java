package com.dodibo.learncore.elearningcore.grading.ai;

import com.dodibo.learncore.elearningcore.grading.Grade;

/** @param feedback one or two sentences for the student, in the language of their answer */
public record AiGrade(Grade grade, String feedback) {
}
