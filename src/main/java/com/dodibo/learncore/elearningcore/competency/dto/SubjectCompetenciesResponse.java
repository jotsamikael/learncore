package com.dodibo.learncore.elearningcore.competency.dto;

import java.math.BigDecimal;
import java.util.List;

/** One subject with its competencies, the weakest first and the unknown ones last. */
public record SubjectCompetenciesResponse(String categoryUuid, String categoryName, List<Competency> competencies) {

    /**
     * @param uuid              also the categoryUuid of a training on this competency
     * @param percentage        questions whose last answer was right; null while the status is UNKNOWN
     * @param answeredQuestions different questions answered
     */
    public record Competency(
            String uuid, String name, CompetencyStatus status, BigDecimal percentage, long answeredQuestions) {
    }
}
