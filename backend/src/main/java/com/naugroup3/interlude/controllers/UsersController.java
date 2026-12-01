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
    public List<UserResponse> listUsers(@AuthenticationPrincipal UserDetails principal) {
        final Long user_id = current_user_service.requireUserId(principal);
        return user_repository.findByIdNotOrderByUsernameAsc(user_id).stream()
            .map(UsersController::toUserResponse).toList();
    }

    @GetMapping("/{id}")
    public UserResponse getUser(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        current_user_service.requireUserId(principal);
        final User user = user_repository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return toUserResponse(user);
    }

    @GetMapping("/name/{username}")
    public UserResponse getUserByUsername(@PathVariable String username, @AuthenticationPrincipal UserDetails principal) {
        current_user_service.requireUserId(principal);
        return toUserResponse(requireUser(username));
    }

    @GetMapping("/{username}/top/tracks")
    public List<TopTrack> topTracks(@PathVariable String username, @RequestParam(defaultValue = "10") int limit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validateLimit(limit);
        return top_items_service.topTracks(requireViewableUserId(username, principal), limit);
    }

    @GetMapping("/{username}/top/artists")
    public List<TopArtist> topArtists(@PathVariable String username, @RequestParam(defaultValue = "10") int limit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validateLimit(limit);
        return top_items_service.topArtists(requireViewableUserId(username, principal), limit);
    }

    @GetMapping("/{username}/top/artists/summaries")
    public List<TopArtistWithSummary> topArtistSummaries(@PathVariable String username, @RequestParam(defaultValue = "5") int limit, @RequestParam(defaultValue = "3") int summaryLimit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validateLimit(limit);
        MeController.validateLimit(summaryLimit);
        return top_items_service.topArtistSummaries(requireViewableUserId(username, principal), limit, summaryLimit);
    }

    @GetMapping("/{username}/top/albums")
    public List<TopAlbum> topAlbums(@PathVariable String username, @RequestParam(defaultValue = "10") int limit, @AuthenticationPrincipal UserDetails principal) {
        MeController.validateLimit(limit);
        return top_items_service.topAlbums(requireViewableUserId(username, principal), limit);
    }

    @GetMapping("/{username}/top/genres")
    public List<TopGenre> topGenres(@PathVariable String username, @AuthenticationPrincipal UserDetails principal) {
        return top_items_service.topGenres(requireViewableUserId(username, principal));
    }

    @GetMapping("/{username}/top/moods")
    public List<TopMood> topMoods(@PathVariable String username, @AuthenticationPrincipal UserDetails principal) {
        return top_items_service.topMoods(requireViewableUserId(username, principal));
    }

    private User requireUser(String username) {
        return user_repository.findByUsername(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Long requireViewableUserId(String username, UserDetails principal) {
        current_user_service.requireUserId(principal);
        return requireUser(username).getId();
    }

    private static UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getUsername());
    }
}
