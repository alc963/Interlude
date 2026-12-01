package com.naugroup3.interlude.responses;

public record RecommendedTrack(
    Long id, String name, String artist, String album,
    String genre, String mood,
    String artworkUrl, String previewUrl, String viewUrl,
    double score
) {}
