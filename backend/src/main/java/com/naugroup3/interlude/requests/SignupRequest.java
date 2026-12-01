package com.naugroup3.interlude.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.naugroup3.interlude.utils.Validator;

public record SignupRequest(
        @NotBlank(message = "Username can't be blank") @Pattern(regexp = Validator.USERNAME_REGEX, message = "Username must be 3-16 characters: letters, numbers, _ or -") String username,
        @Email(message = "Invalid email format") @NotBlank(message = "Email can't be blank") String email,
        @NotBlank(message = "Password can't be blank") @Size(min = 8, message = "Password must be at least 8 charcters long") String password) {}
