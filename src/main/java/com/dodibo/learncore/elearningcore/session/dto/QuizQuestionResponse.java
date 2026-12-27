package com.dodibo.learncore.elearningcore.session.dto;

import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;

import java.util.List;

/**
 * A question as the student sees it.
 *
 * @param answerFormat written questions only: which keyboard to show
 * @param bookmarkUuid null when the student has not saved the question
 * @param correction   null for the weekly exam: its answers never leave the server
 */
public record QuizQuestionResponse(
        String uuid,
        int position,
        QuestionType questionType,
        DifficultyLevel difficultyLevel,
        String questionText,
        String imageUrl,
        String categoryUuid,
        String categoryName,
        boolean multipleAnswers,
        AnswerFormat answerFormat,
        String bookmarkUuid,
        List<Option> options,
        Correction correction
) {
    /** Deliberately has no "correct" field. */
    public record Option(String uuid, String optionText, String imageUrl) {
    }

    public record Correction(List<String> correctOptionUuids, String explanation) {
    }
}
