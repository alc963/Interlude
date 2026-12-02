package com.naugroup3.interlude.responses;

import com.naugroup3.interlude.entities.Friendship;

public record FriendRequestResponse(Long id, String username, Friendship.Status status) {}
