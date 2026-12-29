package com.dodibo.learncore.elearningcore.lesson.dto;

import java.time.LocalDateTime;

/** When a student last worked on a category. */
public record CategoryActivity(Long categoryId, LocalDateTime lastAt) {
}
