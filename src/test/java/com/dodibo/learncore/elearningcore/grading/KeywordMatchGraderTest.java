package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.GradingCriterion;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.KeywordMatchMode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class KeywordMatchGraderTest {

    private final KeywordMatchGrader grader = new KeywordMatchGrader();

    @Test
    void eachCriterionEarnsItsOwnPoints() {
        Question question = question("5",
                criterion("2", KeywordMatchMode.ANY, Set.of("médiane", "median"), Set.of()),
                criterion("3", KeywordMatchMode.ALL, Set.of("somme", "nombre de valeurs"), Set.of()));

        assertThat(score(question, "La MEDIANE")).isEqualByComparingTo("2");
        assertThat(score(question, "la somme")).isEqualByComparingTo("0");
        assertThat(score(question, "Somme / Nombre  de valeurs")).isEqualByComparingTo("3");
        assertThat(grade(question, "median, somme, nombre de valeurs").isCorrect()).isTrue();
        assertThat(grade(question, "median").isCorrect()).isFalse();
    }

    @Test
    void aForbiddenKeywordLosesTheCriterion() {
        Question question = question("1", criterion("1", KeywordMatchMode.ANY, Set.of("moyenne"), Set.of("médiane")));
        assertThat(score(question, "la moyenne")).isEqualByComparingTo("1");
        assertThat(score(question, "la moyenne ou la mediane")).isEqualByComparingTo("0");
    }

    @Test
    void onlyWholeWordsCount() {
        Question question = question("1", criterion("1", KeywordMatchMode.ANY, Set.of("art", "50%"), Set.of()));
        assertThat(score(question, "party")).isEqualByComparingTo("0");
        assertThat(score(question, "l'art.")).isEqualByComparingTo("1");
        assertThat(score(question, "environ 50%")).isEqualByComparingTo("1");
        assertThat(score(question, "150%")).isEqualByComparingTo("0");
    }

    private BigDecimal score(Question question, String text) {
        return grade(question, text).score();
    }

    private Grade grade(Question question, String text) {
        assertThat(grader.supports(question)).isTrue();
        return grader.grade(question, new GivenAnswer(Set.of(), Set.of(), text));
    }

    private static Question question(String maxScore, GradingCriterion... criteria) {
        return Question.builder().writtenAnswerConfig(WrittenAnswerConfig.builder()
                .gradingStrategy(GradingStrategy.KEYWORD_MATCH).maxScore(new BigDecimal(maxScore))
                .gradingCriteria(List.of(criteria)).build()).build();
    }

    private static GradingCriterion criterion(
            String score, KeywordMatchMode mode, Set<String> keywords, Set<String> forbidden) {
        return GradingCriterion.builder().title("t").description("d").score(new BigDecimal(score))
                .keywordMatchMode(mode).keywords(keywords).forbiddenKeywords(forbidden).build();
    }
}
