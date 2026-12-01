package com.naugroup3.interlude.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.AlbumPlays;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.ArtistPlays;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.TrackPlays;
import com.naugroup3.interlude.responses.top.TopArtistWithSummary;

@ExtendWith(MockitoExtension.class)
class TopItemsServiceTest {
    @Mock private SpotifyRecentlyPlayedRepository recently_played_repo;
    @InjectMocks private TopItemsService service;

    private static ArtistPlays artist(String uri, String name, long plays) {
        ArtistPlays artist = mock(ArtistPlays.class);
        when(artist.getArtistUri()).thenReturn(uri);
        when(artist.getArtistName()).thenReturn(name);
        when(artist.getPlayCount()).thenReturn(plays);
        return artist;
    }

    private static TrackPlays track(String uri, String artist_uri) {
        TrackPlays track = mock(TrackPlays.class);
        when(track.getTrackUri()).thenReturn(uri);
        when(track.getArtistUri()).thenReturn(artist_uri);
        return track;
    }

    private static AlbumPlays album(String uri, String artist_uri) {
        AlbumPlays album = mock(AlbumPlays.class);
        when(album.getAlbumUri()).thenReturn(uri);
        when(album.getArtistUri()).thenReturn(artist_uri);
        return album;
    }

    @Test
    void top_artist_summaries_pairs_each_artist_with_their_own_tracks_and_albums() {
        ArtistPlays a = artist("artist:a", "A", 9);
        ArtistPlays b = artist("artist:b", "B", 4);
        TrackPlays a_track = track("track:a", "artist:a");
        TrackPlays b_track = track("track:b", "artist:b");
        AlbumPlays a_album = album("album:a", "artist:a");
        AlbumPlays b_album = album("album:b", "artist:b");
        when(recently_played_repo.find_top_artists(1L, PageRequest.of(0, 2))).thenReturn(List.of(a, b));
        when(recently_played_repo.find_top_tracks_by_artist(1L, "artist:a", PageRequest.of(0, 3))).thenReturn(List.of(a_track));
        when(recently_played_repo.find_top_tracks_by_artist(1L, "artist:b", PageRequest.of(0, 3))).thenReturn(List.of(b_track));
        when(recently_played_repo.find_top_albums_by_artist(1L, "artist:a", PageRequest.of(0, 3))).thenReturn(List.of(a_album));
        when(recently_played_repo.find_top_albums_by_artist(1L, "artist:b", PageRequest.of(0, 3))).thenReturn(List.of(b_album));

        List<TopArtistWithSummary> summaries = service.top_artist_summaries(1L, 2, 3);

        assertThat(summaries).extracting(s -> s.artist().id()).containsExactly("artist:a", "artist:b");
        assertThat(summaries.get(0).tracks()).extracting(t -> t.id()).containsExactly("track:a");
        assertThat(summaries.get(0).albums()).extracting(t -> t.id()).containsExactly("album:a");
        assertThat(summaries.get(1).tracks()).extracting(t -> t.id()).containsExactly("track:b");
        assertThat(summaries.get(1).albums()).extracting(t -> t.id()).containsExactly("album:b");
    }
}
