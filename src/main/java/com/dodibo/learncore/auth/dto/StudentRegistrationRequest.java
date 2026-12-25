package com.dodibo.learncore.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentRegistrationRequest {

    @NotBlank(message = "Username is mandatory")
    @Size(max = 50, message = "Username must be at most 50 characters")
    private String username;

    @NotBlank(message = "email is mandatory")
    @Email(message = "email is not formatted")
    @Size(max = 150, message = "email must be at most 150 characters")
    private String email;

    // BCrypt cannot hash more than 72 bytes
    @NotBlank(message = "Password is mandatory")
    @Size(min = 8, message = "Password should be 8 character minimum")
    @Size(max = 72, message = "Password must be at most 72 characters")
    private String password;

    /** Optional, like the two fields below: the mobile app does not ask for them. */
    @Size(max = 100, message = "Firstname must be at most 100 characters")
    private String firstname;

    @Size(max = 100, message = "Lastname must be at most 100 characters")
    private String lastname;

    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;
}
