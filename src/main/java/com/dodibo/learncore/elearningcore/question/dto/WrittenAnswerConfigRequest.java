package com.dodibo.learncore.elearningcore.question.dto;

import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Which fields apply depends on gradingStrategy; QuestionTypeValidator rejects the others.
 */
@Getter
@Setter
public class WrittenAnswerConfigRequest {

    @NotBlank
    private String referenceAnswer;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = false, message = "maxScore must be greater than 0")
    private BigDecimal maxScore;

    @NotNull
    private GradingStrategy gradingStrategy;

    /** SEMANTIC_SIMILARITY only: required, greater than 0 and at most 1. */
    private Double minimumScoreThreshold;

    /** EXACT_MATCH only. Defaults to TEXT. */
    private AnswerFormat answerFormat;

    /** EXACT_MATCH with NUMBER format only. */
    @DecimalMin(value = "0.0", message = "numericTolerance cannot be negative")
    private BigDecimal numericTolerance;

    /** EXACT_MATCH and SEMANTIC_SIMILARITY only. */
    @Size(max = 20, message = "At most 20 accepted answers")
    private List<@Size(max = 500, message = "Accepted answers are limited to 500 characters") String> acceptedAnswers = new ArrayList<>();

    /** RUBRIC and AI only. */
    @Size(max = 2000, message = "Grading instructions are limited to 2000 characters")
    private String gradingInstructions;

    @Valid
    private List<GradingCriterionRequest> gradingCriteria = new ArrayList<>();
}
