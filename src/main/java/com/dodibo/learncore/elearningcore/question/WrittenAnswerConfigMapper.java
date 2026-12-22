package com.dodibo.learncore.elearningcore.question;

import com.dodibo.learncore.elearningcore.grading.AnswerNormalizer;
import com.dodibo.learncore.elearningcore.question.dto.GradingCriterionRequest;
import com.dodibo.learncore.elearningcore.question.dto.GradingCriterionResponse;
import com.dodibo.learncore.elearningcore.question.dto.WrittenAnswerConfigRequest;
import com.dodibo.learncore.elearningcore.question.dto.WrittenAnswerConfigResponse;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.KeywordMatchMode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class WrittenAnswerConfigMapper {

    public WrittenAnswerConfig toEntity(WrittenAnswerConfigRequest request, Question question) {
        if (request == null) {
            return null;
        }
        WrittenAnswerConfig config = WrittenAnswerConfig.builder()
                .question(question)
                .gradingCriteria(new ArrayList<>())
                .acceptedAnswers(new ArrayList<>())
                .build();
        applyUpdate(config, request);
        return config;
    }

    public void applyUpdate(WrittenAnswerConfig config, WrittenAnswerConfigRequest request) {
        String reference = request.getReferenceAnswer().trim();
        config.setReferenceAnswer(reference);
        config.setMaxScore(request.getMaxScore());
        config.setGradingStrategy(request.getGradingStrategy());
        config.setMinimumScoreThreshold(request.getMinimumScoreThreshold());
        config.setAnswerFormat(request.getAnswerFormat() == null ? AnswerFormat.TEXT : request.getAnswerFormat());
        config.setNumericTolerance(request.getNumericTolerance());
        config.setGradingInstructions(blankToNull(request.getGradingInstructions()));

        // Replace contents in place: Hibernate tracks these collection instances.
        config.getAcceptedAnswers().clear();
        config.getAcceptedAnswers().addAll(cleanAcceptedAnswers(reference, request.getAcceptedAnswers()));
        config.getGradingCriteria().clear();
        applyCriteria(request, config);
    }

    public WrittenAnswerConfigResponse toResponse(WrittenAnswerConfig config) {
        if (config == null) {
            return null;
        }
        List<GradingCriterionResponse> criteria = config.getGradingCriteria() == null
                ? List.of()
                : config.getGradingCriteria().stream().map(this::toCriterionResponse).toList();
        return new WrittenAnswerConfigResponse(
                config.getUuid(),
                config.getReferenceAnswer(),
                config.getMaxScore(),
                config.getGradingStrategy(),
                config.getMinimumScoreThreshold(),
                config.getAnswerFormat(),
                config.getNumericTolerance(),
                config.getAcceptedAnswers() == null ? List.of() : List.copyOf(config.getAcceptedAnswers()),
                config.getGradingInstructions(),
                criteria
        );
    }

    private void applyCriteria(WrittenAnswerConfigRequest request, WrittenAnswerConfig config) {
        if (request.getGradingCriteria() == null) {
            return;
        }
        for (GradingCriterionRequest criterionRequest : request.getGradingCriteria()) {
            config.getGradingCriteria().add(toCriterionEntity(criterionRequest, config));
        }
    }

    private GradingCriterion toCriterionEntity(GradingCriterionRequest request, WrittenAnswerConfig config) {
        return GradingCriterion.builder()
                .writtenAnswerConfig(config)
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .score(request.getScore())
                .keywords(new HashSet<>(cleanTerms(request.getKeywords())))
                .keywordMatchMode(request.getKeywordMatchMode() == null
                        ? KeywordMatchMode.ANY : request.getKeywordMatchMode())
                .forbiddenKeywords(new HashSet<>(cleanTerms(request.getForbiddenKeywords())))
                .build();
    }

    private GradingCriterionResponse toCriterionResponse(GradingCriterion criterion) {
        return new GradingCriterionResponse(
                criterion.getUuid(),
                criterion.getTitle(),
                criterion.getDescription(),
                criterion.getScore(),
                criterion.getKeywords() == null ? Set.of() : new HashSet<>(criterion.getKeywords()),
                criterion.getKeywordMatchMode(),
                criterion.getForbiddenKeywords() == null ? Set.of() : new HashSet<>(criterion.getForbiddenKeywords())
        );
    }

    /**
     * Trimmed, non-blank, without duplicates that differ only by case or accents, and without
     * repeats of the reference answer.
     */
    private static List<String> cleanAcceptedAnswers(String reference, Collection<String> values) {
        Set<String> seen = new HashSet<>();
        seen.add(AnswerNormalizer.normalizeText(reference));
        List<String> result = new ArrayList<>();
        for (String value : values == null ? List.<String>of() : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String trimmed = value.trim();
            if (seen.add(AnswerNormalizer.normalizeText(trimmed))) {
                result.add(trimmed);
            }
        }
        return result;
    }

    /** Trimmed, non-blank, first spelling kept when terms differ only by case or accents. */
    private static Set<String> cleanTerms(Collection<String> values) {
        Map<String, String> byNormalized = new LinkedHashMap<>();
        for (String value : values == null ? List.<String>of() : values) {
            if (value != null && !value.isBlank()) {
                byNormalized.putIfAbsent(AnswerNormalizer.normalizeText(value), value.trim());
            }
        }
        return new LinkedHashSet<>(byNormalized.values());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
