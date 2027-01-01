package com.dodibo.learncore.elearningcore.session;

import java.util.List;

/** Published when submitted answers need the AI. */
record AnswersToGrade(List<Long> answerIds) {
}
