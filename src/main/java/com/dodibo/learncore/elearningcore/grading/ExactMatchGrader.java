package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Grades EXACT_MATCH answers against the reference answer and the accepted alternatives.
 * <ul>
 *   <li>TEXT: letter case, accents and extra whitespace are ignored ("Élève" = "eleve").</li>
 *   <li>NUMBER: compared as numbers ("2,5" = "2.5" = "2.50"), within numericTolerance if set.</li>
 * </ul>
 * Exact match is all-or-nothing: the answer earns maxScore or 0.
 */
@Component
public class ExactMatchGrader implements AnswerGrader {

    @Override
    public boolean supports(Question question) {
        WrittenAnswerConfig config = question.getWrittenAnswerConfig();
        return config != null && config.getGradingStrategy() == GradingStrategy.EXACT_MATCH;
    }

    @Override
    public Grade grade(Question question, GivenAnswer answer) {
        WrittenAnswerConfig config = question.getWrittenAnswerConfig();
        return Grade.allOrNothing(matches(config, answer.text()), config.getMaxScore());
    }

    public boolean matches(WrittenAnswerConfig config, String answer) {
        if (config.getGradingStrategy() != GradingStrategy.EXACT_MATCH) {
            throw new IllegalArgumentException("Not an EXACT_MATCH question: " + config.getGradingStrategy());
        }
        List<String> expected = new ArrayList<>();
        expected.add(config.getReferenceAnswer());
        if (config.getAcceptedAnswers() != null) {
            expected.addAll(config.getAcceptedAnswers());
        }

        if (config.getAnswerFormat() == AnswerFormat.NUMBER) {
            return matchesNumber(expected, answer, config.getNumericTolerance());
        }
        String normalizedAnswer = AnswerNormalizer.normalizeText(answer);
        return !normalizedAnswer.isEmpty()
                && expected.stream().map(AnswerNormalizer::normalizeText).anyMatch(normalizedAnswer::equals);
    }

    public BigDecimal score(WrittenAnswerConfig config, String answer) {
        return matches(config, answer) ? config.getMaxScore() : BigDecimal.ZERO;
    }

    private boolean matchesNumber(List<String> expected, String answer, BigDecimal tolerance) {
        Optional<BigDecimal> given = AnswerNormalizer.parseNumber(answer);
        if (given.isEmpty()) {
            return false;
        }
        BigDecimal allowed = tolerance == null ? BigDecimal.ZERO : tolerance;
        return expected.stream()
                .map(AnswerNormalizer::parseNumber)
                .flatMap(Optional::stream)
                .anyMatch(value -> value.subtract(given.get()).abs().compareTo(allowed) <= 0);
    }
}
