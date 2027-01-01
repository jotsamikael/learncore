package com.dodibo.learncore.elearningcore.category.dto;

import java.util.List;

/** @param questionCount questions of this category itself, without its sub-categories */
public record CategoryResponse(
        String uuid,
        String name,
        String slug,
        String description,
        String imageUrl,
        String parentUuid,
        String parentName,
        String languageUuid,
        String languageCode,
        boolean competency,
        long questionCount
        //List<CategoryResponse> categoryResponses
) {
}
