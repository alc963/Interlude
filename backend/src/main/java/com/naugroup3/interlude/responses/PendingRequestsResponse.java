package com.naugroup3.interlude.responses;

import java.util.List;

public record PendingRequestsResponse(List<PendingRequest> incoming, List<PendingRequest> outgoing) {}
