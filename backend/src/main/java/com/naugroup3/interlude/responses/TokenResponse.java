package com.naugroup3.interlude.responses;

public record TokenResponse(String accessToken, String tokenType, String refreshToken) {}
