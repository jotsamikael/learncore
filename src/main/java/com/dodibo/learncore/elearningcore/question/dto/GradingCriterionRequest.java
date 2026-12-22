package com.dodibo.learncore.elearningcore.question.dto;

import com.dodibo.learncore.elearningcore.question.enums.KeywordMatchMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class GradingCriterionRequest {

    @NotBlank(message = "Criterion title is required")
    @Size(max = 255, message = "Criterion title is limited to 255 characters")
    private String title;

    @NotBlank(message = "Criterion description is required")
    private String description;

    @NotNull(message = "Criterion score is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Criterion score must be greater than 0")
    private BigDecimal score;

    private Set<@Size(max = 255, message = "Keywords are limited to 255 characters") String> keywords = new HashSet<>();

    /** Defaults to ANY. */
    private KeywordMatchMode keywordMatchMode;

    /** KEYWORD_MATCH only. */
    private Set<@Size(max = 255, message = "Keywords are limited to 255 characters") String> forbiddenKeywords = new HashSet<>();
}
