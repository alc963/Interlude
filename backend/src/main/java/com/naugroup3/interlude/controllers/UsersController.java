package com.naugroup3.interlude.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.naugroup3.interlude.entities.User;
import com.naugroup3.interlude.repositories.UserRepository;
import com.naugroup3.interlude.responses.UserResponse;
import com.naugroup3.interlude.responses.top.TopAlbum;
import com.naugroup3.interlude.responses.top.TopArtist;
import com.naugroup3.interlude.responses.top.TopArtistWithSummary;
import com.naugroup3.interlude.responses.top.TopGenre;
import com.naugroup3.interlude.responses.top.TopMood;
import com.naugroup3.interlude.responses.top.TopTrack;
import com.naugroup3.interlude.services.CurrentUserService;
import com.naugroup3.interlude.services.TopItemsService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UsersController {
    private final UserRepository user_repository;
    private final CurrentUserService current_user_service;
    private final TopItemsService top_items_service;

    @GetMapping
    public List<UserResponse> list_users(@AuthenticationPrincipal UserDetails principal) {
        final Long user_id = current_user_service.require_user_id(principal);
        return user_repository.findByIdNotOrderByUsernameAsc(user_id).stream()
            .map(UsersController::to_user_response).toList();
    }

    @GetMapping("/{id}")
    public UserResponse get_user(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        current_user_service.require_user_id(principal);
        final User user = user_repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return to_user_response(user);
    }

    @GetMapping("/name/{username}")
    public UserResponse get_user_by_username(@PathVariable String username, @AuthenticationPrincipal UserDetails principal) {
        current_user_service.require_user_id(principal);
        return to_user_response(require_user(username));
    }

    @GetMapping("/{username}/top/tracks")
    public List<TopTrack> top_tracks(@PathVariable String username, @RequestParam(defaultValue = "10") int limit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validate_limit(limit);
        return top_items_service.top_tracks(require_viewable_user_id(username, principal), limit);
    }

    @GetMapping("/{username}/top/artists")
    public List<TopArtist> top_artists(@PathVariable String username, @RequestParam(defaultValue = "10") int limit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validate_limit(limit);
        return top_items_service.top_artists(require_viewable_user_id(username, principal), limit);
    }

    @GetMapping("/{username}/top/artists/summaries")
    public List<TopArtistWithSummary> top_artist_summaries(@PathVariable String username, @RequestParam(defaultValue = "5") int limit, @RequestParam(defaultValue = "3") int summaryLimit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validate_limit(limit);
        MeController.validate_limit(summaryLimit);
        return top_items_service.top_artist_summaries(require_viewable_user_id(username, principal), limit, summaryLimit);
    }

    @GetMapping("/{username}/top/albums")
    public List<TopAlbum> top_albums(@PathVariable String username, @RequestParam(defaultValue = "10") int limit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validate_limit(limit);
        return top_items_service.top_albums(require_viewable_user_id(username, principal), limit);
    }

    @GetMapping("/{username}/top/genres")
    public List<TopGenre> top_genres(@PathVariable String username, @AuthenticationPrincipal UserDetails principal) {
        return top_items_service.top_genres(require_viewable_user_id(username, principal));
    }

    @GetMapping("/{username}/top/moods")
    public List<TopMood> top_moods(@PathVariable String username, @AuthenticationPrincipal UserDetails principal) {
        return top_items_service.top_moods(require_viewable_user_id(username, principal));
    }

    private User require_user(String username) {
        return user_repository.findByUsername(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Long require_viewable_user_id(String username, UserDetails principal) {
        current_user_service.require_user_id(principal);
        return require_user(username).getId();
    }

    private static UserResponse to_user_response(User user) {
        return new UserResponse(user.getId(), user.getUsername());
    }
}
