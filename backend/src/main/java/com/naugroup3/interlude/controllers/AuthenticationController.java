package com.naugroup3.interlude.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;

import com.naugroup3.interlude.entities.RefreshToken;
import com.naugroup3.interlude.entities.User;
import com.naugroup3.interlude.exceptions.TokenRefreshException;
import com.naugroup3.interlude.repositories.UserRepository;
import com.naugroup3.interlude.requests.LoginRequest;
import com.naugroup3.interlude.requests.SignupRequest;
import com.naugroup3.interlude.requests.TokenRefreshRequest;
import com.naugroup3.interlude.responses.TokenResponse;
import com.naugroup3.interlude.responses.UsernameCheckResponse;
import com.naugroup3.interlude.services.RefreshTokenService;
import com.naugroup3.interlude.services.UsernameService;
import com.naugroup3.interlude.utils.Validator;
import com.naugroup3.interlude.utils.jwt.JWTUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {
    private final UserRepository user_repository;
    private final UsernameService username_service;
    private final PasswordEncoder password_encoder;
    private final AuthenticationManager authentication_manager;
    private final JWTUtils jwt_utils;
    private final RefreshTokenService refresh_token_service;

    @GetMapping("/username-check")
    public UsernameCheckResponse username_check(@RequestParam String username) {
        if (!Validator.validate_username(username))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid username");
        return new UsernameCheckResponse(username_service.exists(username));
    }

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request) {
        if (user_repository.existsByEmailIgnoreCase(request.email()))
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Email already used");
        if (username_service.exists(request.username()))
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Username already used");
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email().toLowerCase());
        user.setPassword_hash(password_encoder.encode(request.password()));
        try {
            user = user_repository.save(user);
        } catch (DataIntegrityViolationException e) {
            // race condition
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Email or username already used");
        }
        username_service.insert(user.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(create_token_response(user));
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticate(@Valid @RequestBody LoginRequest request) {
        final UsernamePasswordAuthenticationToken auth_token = new UsernamePasswordAuthenticationToken(request.email(),
                request.password());
        try {
            authentication_manager.authenticate(auth_token);
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid email or password");
        }

        final User user = user_repository.findByEmail(request.email())
                .orElseThrow(() -> new TokenRefreshException("Authenticated user was not found"));
        return ResponseEntity.ok(create_token_response(user));
    }

    @PostMapping("/refreshtoken")
    public ResponseEntity<?> refresh_token(@Valid @RequestBody TokenRefreshRequest request) {
        final RefreshToken refresh_token = refresh_token_service.findByToken(request.refreshToken())
                .orElseThrow(() -> new TokenRefreshException("Refresh token was not found"));
        refresh_token_service.verifyExpiration(refresh_token);
        return ResponseEntity.ok(create_token_response(refresh_token.getUser(), refresh_token.getToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody TokenRefreshRequest request) {
        refresh_token_service.deleteByToken(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    private TokenResponse create_token_response(User user) {
        final RefreshToken refresh_token = refresh_token_service.createRefreshToken(user.getId());
        return create_token_response(user, refresh_token.getToken());
    }

    private TokenResponse create_token_response(User user, String refresh_token) {
        return new TokenResponse(jwt_utils.generate_token(user.getEmail()), "Bearer", refresh_token);
    }

}