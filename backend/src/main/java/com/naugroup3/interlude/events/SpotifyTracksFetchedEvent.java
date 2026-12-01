package com.naugroup3.interlude.events;

import java.util.List;

import com.naugroup3.interlude.external.spotify.SpotifyTrack;

public record SpotifyTracksFetchedEvent(List<SpotifyTrack> tracks) {}
