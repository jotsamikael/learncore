package com.dodibo.learncore.elearningcore.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** @param categoryUuid the category or competency that receives the questions */
public record MoveQuestionsRequest(
        @NotEmpty(message = "questionUuids is mandatory")
        @Size(max = 100, message = "Move at most 100 questions at a time")
        Set<@NotBlank String> questionUuids,
        @NotBlank(message = "categoryUuid is mandatory")
        String categoryUuid
) {
}
