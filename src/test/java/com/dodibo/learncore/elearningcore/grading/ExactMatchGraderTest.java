package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExactMatchGraderTest {

    private final ExactMatchGrader grader = new ExactMatchGrader();

    @ParameterizedTest
    @ValueSource(strings = {"Élève studieux", "eleve studieux", "ELEVE STUDIEUX", "  élève   Studieux ", "ÉLÈVE STUDIEUX"})
    void textIgnoresCaseAccentsAndWhitespace(String answer) {
        assertThat(grader.matches(text("élève studieux"), answer)).isTrue();
    }

    @Test
    void textStillRequiresTheSameWords() {
        WrittenAnswerConfig config = text("élève studieux");
        assertThat(grader.matches(config, "élèves studieux")).isFalse();
        assertThat(grader.matches(config, "")).isFalse();
        assertThat(grader.matches(config, null)).isFalse();
    }

    @Test
    void textExpandsLigatures() {
        assertThat(grader.matches(text("cœur"), "COEUR")).isTrue();
    }

    @Test
    void acceptedAnswersAreAlsoMatched() {
        WrittenAnswerConfig config = text("Paris");
        config.getAcceptedAnswers().add("Lutèce");
        assertThat(grader.matches(config, "lutece")).isTrue();
        assertThat(grader.score(config, "lutece")).isEqualByComparingTo("2");
        assertThat(grader.score(config, "Lyon")).isEqualByComparingTo("0");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2,5", "2.5", "2.50", " 2,5 "})
    void numbersAcceptCommaOrDot(String answer) {
        assertThat(grader.matches(number("2.5", null), answer)).isTrue();
    }

    @Test
    void numbersUseToleranceWhenSet() {
        assertThat(grader.matches(number("3.14", null), "3.15")).isFalse();
        assertThat(grader.matches(number("3.14", new BigDecimal("0.01")), "3,15")).isTrue();
        assertThat(grader.matches(number("3.14", new BigDecimal("0.01")), "3.16")).isFalse();
    }

    @Test
    void numbersReadFrenchThousandSeparators() {
        assertThat(grader.matches(number("1000.5", null), "1 000,5")).isTrue();
        assertThat(grader.matches(number("1000.5", null), "1\u202F000,5")).isTrue();
    }

    @Test
    void nonNumericAnswerNeverMatchesANumber() {
        assertThat(grader.matches(number("2.5", null), "two and a half")).isFalse();
        assertThat(grader.matches(number("2.5", null), "2.5.1")).isFalse();
    }

    private static WrittenAnswerConfig text(String reference) {
        return config(reference, AnswerFormat.TEXT, null);
    }

    private static WrittenAnswerConfig number(String reference, BigDecimal tolerance) {
        return config(reference, AnswerFormat.NUMBER, tolerance);
    }

    private static WrittenAnswerConfig config(String reference, AnswerFormat format, BigDecimal tolerance) {
        return WrittenAnswerConfig.builder()
                .referenceAnswer(reference)
                .maxScore(new BigDecimal("2"))
                .gradingStrategy(GradingStrategy.EXACT_MATCH)
                .answerFormat(format)
                .numericTolerance(tolerance)
                .acceptedAnswers(new ArrayList<>(List.of()))
                .build();
    }
}
