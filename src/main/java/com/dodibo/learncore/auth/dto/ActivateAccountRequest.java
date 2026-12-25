package com.dodibo.learncore.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ActivateAccountRequest {

    /** The address the code was sent to. */
    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String token;
}
