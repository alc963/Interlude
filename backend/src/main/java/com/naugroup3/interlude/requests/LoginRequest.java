package com.naugroup3.interlude.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Email can't be blank") String email,
        @NotBlank @Size(min = 8, message = "Password must be at least 8 charcters long") String password) {}
