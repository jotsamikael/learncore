package com.dodibo.learncore.notification.dto;

import com.dodibo.learncore.notification.DevicePlatform;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param token given to the app by Firebase */
public record RegisterDeviceRequest(
        @NotBlank @Size(max = 512) @Pattern(regexp = "[\\x21-\\x7E]*") String token,
        @NotNull DevicePlatform platform
) {
}
