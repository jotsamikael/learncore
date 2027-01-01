package com.dodibo.learncore.elearningcore.grading;

import com.dodibo.learncore.elearningcore.question.GradingCriterion;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.KeywordMatchMode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Grades KEYWORD_MATCH answers: each criterion earns its points when its keywords appear in the answer
 * and none of its forbidden keywords does. Whole words only, ignoring letter case and accents: "art" is
 * not found in "party", and "erreurs" does not count as "erreur".
 */
@Component
public class KeywordMatchGrader implements AnswerGrader {

    @Override
    public boolean supports(Question question) {
        WrittenAnswerConfig config = question.getWrittenAnswerConfig();
        return config != null && config.getGradingStrategy() == GradingStrategy.KEYWORD_MATCH;
    }

    @Override
    public Grade grade(Question question, GivenAnswer answer) {
        WrittenAnswerConfig config = question.getWrittenAnswerConfig();
        String text = AnswerNormalizer.normalizeText(answer.text());
        BigDecimal score = config.getGradingCriteria().stream()
                .filter(criterion -> isMet(criterion, text))
                .map(GradingCriterion::getScore)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return Grade.ofPoints(score, config.getMaxScore());
    }

    private static boolean isMet(GradingCriterion criterion, String text) {
        Predicate<String> appears = keyword -> containsWord(text, AnswerNormalizer.normalizeText(keyword));
        Set<String> keywords = criterion.getKeywords();
        if (keywords.isEmpty() || criterion.getForbiddenKeywords().stream().anyMatch(appears)) {
            return false;
        }
        return criterion.getKeywordMatchMode() == KeywordMatchMode.ALL
                ? keywords.stream().allMatch(appears)
                : keywords.stream().anyMatch(appears);
    }

    private static boolean containsWord(String text, String word) {
        return !word.isEmpty() && Pattern
                .compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}])")
                .matcher(text).find();
    }
}
