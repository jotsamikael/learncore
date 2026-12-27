package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** MCQ and true/false, worth 1 point: every right option must be chosen, and no wrong one. */
@Component
public class ChoiceGrader implements AnswerGrader {

    @Override
    public boolean supports(Question question) {
        return question.getQuestionType() == QuestionType.MCQ
                || question.getQuestionType() == QuestionType.TRUE_OR_FALSE;
    }

    @Override
    public Grade grade(Question question, GivenAnswer answer) {
        boolean correct = !answer.correctOptionIds().isEmpty()
                && answer.selectedOptionIds().equals(answer.correctOptionIds());
        return Grade.allOrNothing(correct, BigDecimal.ONE);
    }
}
