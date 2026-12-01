package com.naugroup3.interlude.responses;

import java.time.Instant;

public record FriendResponse(Long id, String username, Instant since) {}
