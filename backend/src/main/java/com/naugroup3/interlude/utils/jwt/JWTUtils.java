package com.naugroup3.interlude.utils.jwt;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

@Component
public class JWTUtils {
    @Value("${jwt.secret}")
    private String SECRET_KEY;
    @Value("${jwt.access-expiration-ms:900000}")
    private long expiration_time_ms = 1000L * 60L * 15L;

    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(SECRET_KEY.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String username) {
        return Jwts.builder()
                .setSubject(username)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expiration_time_ms))
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    private Claims getTokenBody(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    public String extractEmail(String token) {
        return getTokenBody(token).getSubject();
    }

    private boolean isTokenExpired(String token) {
        final Date expiration = getTokenBody(token).getExpiration();
        return expiration.before(new Date());
    }

    public boolean validateToken(String token, UserDetails user_details) {
        final String username = extractEmail(token);
        return (username.equals(user_details.getUsername()) && !isTokenExpired(token));
    }
}
