package com.dodibo.learncore.elearningcore.question;

import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;
import com.dodibo.learncore.elearningcore.question.dto.GradingCriterionRequest;
import com.dodibo.learncore.elearningcore.question.dto.WrittenAnswerConfigRequest;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.dodibo.learncore.elearningcore.question.enums.GradingStrategy.*;

/**
 * Guarantees that a written question's configuration contains exactly what its grading strategy
 * needs to grade an answer, and nothing that strategy would silently ignore.
 *
 * <pre>
 * Strategy             Question types        Criteria                 Other fields
 * EXACT_MATCH          STRUCTURAL            not allowed              answerFormat, numericTolerance (NUMBER), acceptedAnswers
 * KEYWORD_MATCH        STRUCTURAL            required, with keywords  forbidden keywords allowed
 * SEMANTIC_SIMILARITY  STRUCTURAL            not allowed              minimumScoreThreshold (required), acceptedAnswers
 * RUBRIC               STRUCTURAL, ESSAY     required                 gradingInstructions
 * AI                   ESSAY                 optional                 gradingInstructions
 * </pre>
 * Criterion scores must always add up to maxScore.
 */
@Component
public class QuestionTypeValidator {

    private static final Map<QuestionType, Set<GradingStrategy>> ALLOWED_STRATEGIES = Map.of(
            QuestionType.STRUCTURAL, Set.of(EXACT_MATCH, KEYWORD_MATCH, SEMANTIC_SIMILARITY, RUBRIC),
            QuestionType.ESSAY, Set.of(RUBRIC, AI)
    );

    public void validateWrittenAnswerConfig(QuestionType questionType, WrittenAnswerConfigRequest config) {
        boolean writtenType = isWrittenType(questionType);

        if (writtenType && config == null) {
            throw new OperationNotPermittedException(
                    "writtenAnswerConfig is required for " + questionType + " questions");
        }
        if (!writtenType && config != null) {
            throw new OperationNotPermittedException(
                    "writtenAnswerConfig is not allowed for " + questionType + " questions");
        }
        if (config != null) {
            validateConfigDetails(questionType, config);
        }
    }

    public boolean isWrittenType(QuestionType questionType) {
        return questionType == QuestionType.STRUCTURAL || questionType == QuestionType.ESSAY;
    }

    public boolean isChoiceType(QuestionType questionType) {
        return questionType == QuestionType.MCQ || questionType == QuestionType.TRUE_OR_FALSE;
    }

    private void validateConfigDetails(QuestionType questionType, WrittenAnswerConfigRequest config) {
        GradingStrategy strategy = config.getGradingStrategy();
        if (!ALLOWED_STRATEGIES.get(questionType).contains(strategy)) {
            throw new OperationNotPermittedException(questionType + " questions require gradingStrategy "
                    + ALLOWED_STRATEGIES.get(questionType).stream().map(Enum::name).sorted()
                    .collect(Collectors.joining(", ", "", "")) + ", not " + strategy);
        }

        validateThreshold(strategy, config.getMinimumScoreThreshold());
        validateExactMatchFields(strategy, config);
        validateAcceptedAnswers(strategy, config);
        validateGradingInstructions(strategy, config.getGradingInstructions());
        validateCriteria(strategy, config);
    }

    private void validateThreshold(GradingStrategy strategy, Double threshold) {
        if (strategy == SEMANTIC_SIMILARITY) {
            if (threshold == null || threshold <= 0 || threshold > 1) {
                throw new OperationNotPermittedException(
                        "SEMANTIC_SIMILARITY requires minimumScoreThreshold greater than 0 and at most 1");
            }
        } else if (threshold != null) {
            throw new OperationNotPermittedException(
                    "minimumScoreThreshold is only used by SEMANTIC_SIMILARITY");
        }
    }

    private void validateExactMatchFields(GradingStrategy strategy, WrittenAnswerConfigRequest config) {
        AnswerFormat format = config.getAnswerFormat() == null ? AnswerFormat.TEXT : config.getAnswerFormat();
        if (strategy != EXACT_MATCH) {
            if (format != AnswerFormat.TEXT) {
                throw new OperationNotPermittedException("answerFormat NUMBER is only used by EXACT_MATCH");
            }
            if (config.getNumericTolerance() != null) {
                throw new OperationNotPermittedException("numericTolerance is only used by EXACT_MATCH");
            }
            return;
        }
        if (format == AnswerFormat.TEXT) {
            if (config.getNumericTolerance() != null) {
                throw new OperationNotPermittedException("numericTolerance requires answerFormat NUMBER");
            }
            return;
        }
        requireNumber(config.getReferenceAnswer(), "referenceAnswer");
        for (String accepted : nonBlank(config.getAcceptedAnswers())) {
            requireNumber(accepted, "Accepted answer \"" + accepted + "\"");
        }
    }

    private void requireNumber(String value, String label) {
        if (AnswerNormalizer.parseNumber(value).isEmpty()) {
            throw new OperationNotPermittedException(
                    label + " must be a number when answerFormat is NUMBER (e.g. 2,5 or 2.5)");
        }
    }

    private void validateAcceptedAnswers(GradingStrategy strategy, WrittenAnswerConfigRequest config) {
        if (strategy != EXACT_MATCH && strategy != SEMANTIC_SIMILARITY && !nonBlank(config.getAcceptedAnswers()).isEmpty()) {
            throw new OperationNotPermittedException(
                    "acceptedAnswers are only used by EXACT_MATCH and SEMANTIC_SIMILARITY");
        }
    }

    private void validateGradingInstructions(GradingStrategy strategy, String instructions) {
        if (instructions != null && !instructions.isBlank() && strategy != RUBRIC && strategy != AI) {
            throw new OperationNotPermittedException("gradingInstructions are only used by RUBRIC and AI");
        }
    }

    private void validateCriteria(GradingStrategy strategy, WrittenAnswerConfigRequest config) {
        List<GradingCriterionRequest> criteria =
                config.getGradingCriteria() == null ? List.of() : config.getGradingCriteria();

        switch (strategy) {
            case EXACT_MATCH, SEMANTIC_SIMILARITY -> {
                if (!criteria.isEmpty()) {
                    throw new OperationNotPermittedException(
                            "gradingCriteria are not used by " + strategy);
                }
                return;
            }
            case KEYWORD_MATCH, RUBRIC -> {
                if (criteria.isEmpty()) {
                    throw new OperationNotPermittedException(
                            "At least one grading criterion is required when gradingStrategy is " + strategy);
                }
            }
            case AI -> {
                if (criteria.isEmpty()) {
                    return;
                }
            }
        }

        for (int i = 0; i < criteria.size(); i++) {
            validateCriterionKeywords(strategy, criteria.get(i), i + 1);
        }
        validateCriteriaTotalScore(config.getMaxScore(), criteria);
    }

    private void validateCriterionKeywords(GradingStrategy strategy, GradingCriterionRequest criterion, int number) {
        Set<String> keywords = normalizedSet(criterion.getKeywords());
        Set<String> forbidden = normalizedSet(criterion.getForbiddenKeywords());

        if (strategy == KEYWORD_MATCH && keywords.isEmpty()) {
            throw new OperationNotPermittedException(
                    "Grading criterion " + number + " needs at least one keyword for KEYWORD_MATCH");
        }
        if (strategy != KEYWORD_MATCH && !forbidden.isEmpty()) {
            throw new OperationNotPermittedException("Forbidden keywords are only used by KEYWORD_MATCH");
        }
        Set<String> overlap = keywords.stream().filter(forbidden::contains).collect(Collectors.toSet());
        if (!overlap.isEmpty()) {
            throw new OperationNotPermittedException("Grading criterion " + number
                    + " lists the same term as keyword and forbidden keyword: " + String.join(", ", overlap));
        }
    }

    private void validateCriteriaTotalScore(BigDecimal maxScore, List<GradingCriterionRequest> criteria) {
        BigDecimal total = criteria.stream()
                .map(GradingCriterionRequest::getScore)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (maxScore.subtract(total).abs().compareTo(new BigDecimal("0.01")) > 0) {
            throw new OperationNotPermittedException(
                    "Sum of grading criterion scores must equal maxScore");
        }
    }

    private static List<String> nonBlank(Collection<String> values) {
        return values == null ? List.of() : values.stream().filter(v -> v != null && !v.isBlank()).toList();
    }

    private static Set<String> normalizedSet(Collection<String> values) {
        return nonBlank(values).stream().map(AnswerNormalizer::normalizeText).collect(Collectors.toSet());
    }
}
