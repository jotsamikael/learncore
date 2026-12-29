package com.dodibo.learncore.user.dto;

import jakarta.validation.constraints.NotBlank;

/** @param password asked again, because the deletion cannot be undone */
public record DeleteAccountRequest(@NotBlank String password) {
}
