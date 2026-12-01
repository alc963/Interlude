package com.naugroup3.interlude.responses;

import java.time.Instant;

public record PendingRequest(Long id, String username, Instant sent_at) {}
