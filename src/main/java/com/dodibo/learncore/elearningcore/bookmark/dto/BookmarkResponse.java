package com.dodibo.learncore.elearningcore.bookmark.dto;

public record BookmarkResponse(
        String uuid,
        String questionUuid,
        String questionText,
        String categoryUuid,
        String categoryName
) {
}
