package com.naugroup3.interlude.responses.top;

import java.util.List;

public record TopArtistSummary(List<TopTrack> tracks, List<TopAlbum> albums) {}
