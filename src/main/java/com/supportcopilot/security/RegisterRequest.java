package com.supportcopilot.security;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "email must not be blank")
        @Email(message = "email must be valid")
        @Size(max = 254, message = "email is too long")
        String email,

        @NotBlank(message = "password must not be blank")
        @Size(min = 8, max = 100, message = "password must be 8 to 100 characters")
        String password,

        @NotBlank(message = "displayName must not be blank")
        @Size(max = 100, message = "displayName is too long")
        String displayName,

        @NotBlank(message = "company must not be blank")
        @Size(max = 80, message = "company name is too long")
        String company) {
}
