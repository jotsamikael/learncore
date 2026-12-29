package com.dodibo.learncore.elearningcore.question;

import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Refuses to add to a quiz an MCQ or true/false question that has no correct option. A quiz session
 * leaves such a question out, so students would get fewer questions than staff assigned.
 */
@Component
@RequiredArgsConstructor
public class AssignableQuestionGuard {

    private final QuestionTypeValidator questionTypeValidator;
    private final QuestionOptionRepository questionOptionRepository;

    public void requireCorrectOption(Question question) {
        if (questionTypeValidator.isChoiceType(question.getQuestionType())
                && !questionOptionRepository.existsByQuestion_IdAndCorrectTrueAndIsDeletedFalse(question.getId())) {
            throw new OperationNotPermittedException(
                    "This question has no correct option: mark one as correct before adding it to a quiz");
        }
    }
}
