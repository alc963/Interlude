package com.naugroup3.interlude.models.spotify;

import java.util.List;

public record SpotifyFullArtist(String id, String name, String uri, List<SpotifyImage> images) {}
