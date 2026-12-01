package com.naugroup3.interlude.controllers.spotify;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;

import com.naugroup3.interlude.external.spotify.SpotifyTokenResponse;
import com.naugroup3.interlude.services.CurrentUserService;
import com.naugroup3.interlude.services.Spotify.SpotifyOAuthService;
import com.naugroup3.interlude.services.Spotify.SpotifySessionService;

import java.security.SecureRandom;
import java.util.Base64;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/auth/spotify") 
public class SpotifyOAuthController {

    private final SpotifyOAuthService spotifyOAuthService;
    private final SpotifySessionService spotifySessionService;
    private final CurrentUserService currentUserService;
    private final String frontendUrl;

    public SpotifyOAuthController( 
        SpotifyOAuthService spotifyOAuthService,
        SpotifySessionService spotifySessionService,
        CurrentUserService currentUserService,
        @Value("${spring.frontend-url}") String frontendUrl
    ) {
        this.spotifyOAuthService = spotifyOAuthService;
        this.spotifySessionService = spotifySessionService;
        this.currentUserService = currentUserService;
        this.frontendUrl = frontendUrl;
    }

    @GetMapping("/login")
    public RedirectView startSpotifyLogin(@RequestParam(required = false) String token, HttpSession session) {
        Long userId = currentUserService.require_user_id(token);
        
        byte[] stateBytes = new byte[32];
        new SecureRandom().nextBytes(stateBytes);
        
        String state = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(stateBytes);

        session.setAttribute("spotify_oauth_state", state);
        session.setAttribute("spotify_oauth_user_id", userId);

        String authorizationUrl = spotifyOAuthService.buildAuthorizationUrl(state);
        
        return new RedirectView(authorizationUrl);
    }

    @GetMapping("/callback")
    public RedirectView handleSpotifyCallback(
        @RequestParam(required = false) String code,
        @RequestParam(required = false) String state,
        @RequestParam(required = false) String error,
        HttpSession session 
    ) {
        Object savedState = session.getAttribute("spotify_oauth_state");
        Object savedUserId = session.getAttribute("spotify_oauth_user_id");
        session.removeAttribute("spotify_oauth_state");
        session.removeAttribute("spotify_oauth_user_id");

        if(!(savedState instanceof String expectedState) || !expectedState.equals(state)
            || !(savedUserId instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid OAuth state");
        }

        if(error != null) {
            return new RedirectView(frontendUrl + "?spotify=denied");
        }

        if(code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing authorization code");
        }

        // save tokens for use by api
        SpotifyTokenResponse tokens = spotifyOAuthService.exchangeCodeForTokens(code);
        spotifySessionService.saveTokens(userId, tokens);

        return new RedirectView(frontendUrl + "?spotify=connected");
    }
}
