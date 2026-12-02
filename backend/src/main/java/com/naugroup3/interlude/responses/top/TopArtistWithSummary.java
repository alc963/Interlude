package com.naugroup3.interlude.responses.top;

import java.util.List;

public record TopArtistWithSummary(TopArtist artist, List<TopTrack> tracks, List<TopAlbum> albums) {}
