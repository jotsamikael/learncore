package com.dodibo.learncore.elearningcore.question.importer.dto;

import java.util.List;

/**
 * The import is all-or-nothing: when errors is not empty, importedCount is 0 and nothing was saved.
 *
 * @param totalRows     question rows found in the file (header and blank rows excluded)
 * @param importedCount questions created
 * @param skippedRows   rows left out because the same question is already in the bank or earlier in the file
 * @param errors        problems to correct, ordered by row
 */
public record QuestionImportResponse(
        int totalRows,
        int importedCount,
        List<Integer> skippedRows,
        List<QuestionImportError> errors
) {
}
