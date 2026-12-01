package com.naugroup3.interlude.external.spotify;

import java.util.List;

public record SpotifyFullArtist(String id, String name, String uri, List<SpotifyImage> images) {}
