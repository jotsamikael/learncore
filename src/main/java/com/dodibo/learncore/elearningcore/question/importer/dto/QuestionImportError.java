package com.dodibo.learncore.elearningcore.question.importer.dto;

/**
 * @param row     row number as shown in Excel (the header is row 1)
 * @param column  column to correct, null when the problem concerns the whole row
 * @param message what is wrong and how to fix it
 */
public record QuestionImportError(int row, String column, String message) {
}
