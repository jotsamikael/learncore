package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.question.dto.CreateQuestionDto;

import java.util.List;

/** A valid row, ready to be saved. */
record ImportedQuestion(int row, CreateQuestionDto question, Category category, String imageUrl, List<Option> options) {

    record Option(String text, boolean correct, String imageUrl) {
    }
}
