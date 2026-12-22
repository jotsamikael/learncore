package com.dodibo.learncore.elearningcore.question.importer;

import com.dodibo.learncore.exception.OperationNotPermittedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionCsvReaderTest {

    private static final String HEADER = "category;question_type;difficulty;question_text\n";

    private final QuestionCsvReader reader = new QuestionCsvReader();

    @ParameterizedTest
    @ValueSource(strings = {",", ";", "\t"})
    void separatorIsDetected(String separator) {
        String csv = (HEADER + "calcul;MCQ;EASY;Élève ?").replace(";", separator);
        assertThat(read(csv).getFirst().get("question_text")).isEqualTo("Élève ?");
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTF-8", "UTF-16", "windows-1252"})
    void encodingIsDetected(String charset) {
        byte[] content = (HEADER + "calcul;MCQ;EASY;Élève à 5 €").getBytes(Charset.forName(charset));
        assertThat(reader.read(content).getFirst().get("question_text")).isEqualTo("Élève à 5 €");
    }

    @Test
    void rowNumbersMatchExcelEvenWithBlankRowsAndMultilineCells() {
        List<QuestionCsvRow> rows = read("\uFEFF" + HEADER + "a;MCQ;EASY;\"ligne 1\nligne 2; suite\"\n;;;\nb;MCQ;EASY;fin\n");
        assertThat(rows).extracting(QuestionCsvRow::number).containsExactly(2, 4);
        assertThat(rows.getFirst().get("question_text")).isEqualTo("ligne 1\nligne 2; suite");
    }

    @Test
    void headersOfTheOriginalSpreadsheetAreUnderstood() {
        QuestionCsvRow row = read("category_or_subcategory_id;language_id;question_type;question;option 1 ;option answer ;"
                + "difficulty level;image url;Reference answer ;Grading Startegy;Maximum score;Pass threshold\n"
                + "1;2;3;4;5;6;7;8;9;10;11;12").getFirst();
        assertThat(row.cells()).containsEntry("category", "1").containsEntry("option_1", "5")
                .containsEntry("correct_options", "6").containsEntry("grading_strategy", "10")
                .containsEntry("similarity_threshold", "12");
    }

    @Test
    void unusableFilesAreRejectedWithAnExplanation() {
        assertRejected("PK\u0003\u0004", "Excel workbook");
        assertRejected("", "empty");
        assertRejected("category;question_type\n", "Missing: difficulty, question_text");
        assertRejected("category;question_type;difficulty;question_text;opton_1\n", "Unknown columns: opton_1");
        assertRejected("category;question_type;difficulty;question_text;question\n", "more than once");
        assertRejected(HEADER, "no questions");
        assertRejected(HEADER + "a;MCQ;EASY;\"never closed", "closing quote");
        assertRejected(HEADER + "a;MCQ;EASY;q\n".repeat(QuestionCsvReader.MAX_ROWS + 1), "more than 500");
    }

    private void assertRejected(String csv, String message) {
        assertThatThrownBy(() -> read(csv)).isInstanceOf(OperationNotPermittedException.class)
                .hasMessageContaining(message);
    }

    private List<QuestionCsvRow> read(String csv) {
        return reader.read(csv.getBytes(StandardCharsets.UTF_8));
    }
}
