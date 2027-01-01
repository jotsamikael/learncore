package com.dodibo.learncore.elearningcore.question;

import com.dodibo.learncore.elearningcore.question.dto.GradingCriterionRequest;
import com.dodibo.learncore.elearningcore.question.dto.WrittenAnswerConfigRequest;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static com.dodibo.learncore.elearningcore.question.enums.GradingStrategy.*;
import static com.dodibo.learncore.elearningcore.question.enums.QuestionType.ESSAY;
import static com.dodibo.learncore.elearningcore.question.enums.QuestionType.STRUCTURAL;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionTypeValidatorTest {

    private final QuestionTypeValidator validator = new QuestionTypeValidator();

    // ---- valid configurations, one per strategy

    @Test
    void validConfigurationsPass() {
        WrittenAnswerConfigRequest numeric = config(EXACT_MATCH);
        numeric.setReferenceAnswer("2,5");
        numeric.setAnswerFormat(AnswerFormat.NUMBER);
        numeric.setNumericTolerance(new BigDecimal("0.01"));
        numeric.setAcceptedAnswers(List.of("2.50"));

        WrittenAnswerConfigRequest keyword = config(KEYWORD_MATCH);
        keyword.setGradingCriteria(List.of(criterion("2", Set.of("causalité"), Set.of("corrélation"))));

        WrittenAnswerConfigRequest semantic = config(SEMANTIC_SIMILARITY);
        semantic.setMinimumScoreThreshold(0.7);

        WrittenAnswerConfigRequest rubric = config(RUBRIC);
        rubric.setGradingCriteria(List.of(criterion("1", Set.of(), Set.of()), criterion("1", Set.of(), Set.of())));
        rubric.setGradingInstructions("Ignore spelling mistakes");

        WrittenAnswerConfigRequest ai = config(AI);

        assertThatCode(() -> {
            validator.validateWrittenAnswerConfig(STRUCTURAL, config(EXACT_MATCH));
            validator.validateWrittenAnswerConfig(STRUCTURAL, numeric);
            validator.validateWrittenAnswerConfig(STRUCTURAL, keyword);
            validator.validateWrittenAnswerConfig(STRUCTURAL, semantic);
            validator.validateWrittenAnswerConfig(STRUCTURAL, rubric);
            validator.validateWrittenAnswerConfig(ESSAY, rubric);
            validator.validateWrittenAnswerConfig(ESSAY, ai);
        }).doesNotThrowAnyException();
    }

    // ---- strategy / type pairing

    @Test
    void essayCannotUseExactMatch() {
        assertRejected(ESSAY, config(EXACT_MATCH), "ESSAY questions require");
    }

    @Test
    void writtenConfigRequiredOnlyForWrittenTypes() {
        assertRejected(STRUCTURAL, null, "required");
        assertRejected(QuestionType.MCQ, config(EXACT_MATCH), "not allowed");
    }

    // ---- keyword match

    @Test
    void keywordMatchWithoutCriteriaIsRejected() {
        assertRejected(STRUCTURAL, config(KEYWORD_MATCH), "At least one grading criterion");
    }

    @Test
    void keywordMatchCriterionNeedsKeywords() {
        WrittenAnswerConfigRequest request = config(KEYWORD_MATCH);
        request.setGradingCriteria(List.of(criterion("2", Set.of(" "), Set.of())));
        assertRejected(STRUCTURAL, request, "needs at least one keyword");
    }

    @Test
    void keywordCannotAlsoBeForbiddenEvenWithDifferentAccents() {
        WrittenAnswerConfigRequest request = config(KEYWORD_MATCH);
        request.setGradingCriteria(List.of(criterion("2", Set.of("Causalité"), Set.of("causalite"))));
        assertRejected(STRUCTURAL, request, "same term");
    }

    @Test
    void criterionScoresMustAddUpToMaxScore() {
        WrittenAnswerConfigRequest request = config(KEYWORD_MATCH);
        request.setGradingCriteria(List.of(criterion("1", Set.of("x"), Set.of())));
        assertRejected(STRUCTURAL, request, "must equal maxScore");
    }

    // ---- semantic threshold

    @Test
    void semanticSimilarityRequiresThresholdBetweenZeroAndOne() {
        assertRejected(STRUCTURAL, config(SEMANTIC_SIMILARITY), "minimumScoreThreshold");
        WrittenAnswerConfigRequest tooHigh = config(SEMANTIC_SIMILARITY);
        tooHigh.setMinimumScoreThreshold(1.5);
        assertRejected(STRUCTURAL, tooHigh, "minimumScoreThreshold");
    }

    @Test
    void thresholdIsRejectedForOtherStrategies() {
        WrittenAnswerConfigRequest request = config(EXACT_MATCH);
        request.setMinimumScoreThreshold(0.7);
        assertRejected(STRUCTURAL, request, "only used by SEMANTIC_SIMILARITY");
    }

    // ---- exact match fields

    @Test
    void numericFormatRequiresNumericAnswers() {
        WrittenAnswerConfigRequest request = config(EXACT_MATCH);
        request.setAnswerFormat(AnswerFormat.NUMBER);
        request.setReferenceAnswer("two and a half");
        assertRejected(STRUCTURAL, request, "must be a number");
    }

    @Test
    void toleranceRequiresNumericFormat() {
        WrittenAnswerConfigRequest request = config(EXACT_MATCH);
        request.setNumericTolerance(new BigDecimal("0.1"));
        assertRejected(STRUCTURAL, request, "requires answerFormat NUMBER");
    }

    @Test
    void fieldsOfOtherStrategiesAreRejected() {
        WrittenAnswerConfigRequest accepted = config(RUBRIC);
        accepted.setGradingCriteria(List.of(criterion("2", Set.of(), Set.of())));
        accepted.setAcceptedAnswers(List.of("other"));
        assertRejected(ESSAY, accepted, "acceptedAnswers");

        WrittenAnswerConfigRequest instructions = config(EXACT_MATCH);
        instructions.setGradingInstructions("be lenient");
        assertRejected(STRUCTURAL, instructions, "gradingInstructions");

        WrittenAnswerConfigRequest criteria = config(EXACT_MATCH);
        criteria.setGradingCriteria(List.of(criterion("2", Set.of(), Set.of())));
        assertRejected(STRUCTURAL, criteria, "not used by EXACT_MATCH");
    }

    private void assertRejected(QuestionType type, WrittenAnswerConfigRequest request, String messagePart) {
        assertThatThrownBy(() -> validator.validateWrittenAnswerConfig(type, request))
                .isInstanceOf(OperationNotPermittedException.class)
                .hasMessageContaining(messagePart);
    }

    private static WrittenAnswerConfigRequest config(GradingStrategy strategy) {
        WrittenAnswerConfigRequest request = new WrittenAnswerConfigRequest();
        request.setReferenceAnswer("reference");
        request.setMaxScore(new BigDecimal("2"));
        request.setGradingStrategy(strategy);
        return request;
    }

    private static GradingCriterionRequest criterion(String score, Set<String> keywords, Set<String> forbidden) {
        GradingCriterionRequest criterion = new GradingCriterionRequest();
        criterion.setTitle("Criterion");
        criterion.setDescription("Description");
        criterion.setScore(new BigDecimal(score));
        criterion.setKeywords(keywords);
        criterion.setForbiddenKeywords(forbidden);
        return criterion;
    }
}
