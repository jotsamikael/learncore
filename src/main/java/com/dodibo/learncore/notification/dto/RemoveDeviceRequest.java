package com.dodibo.learncore.notification.dto;

import jakarta.validation.constraints.NotBlank;

public record RemoveDeviceRequest(@NotBlank String token) {
}
