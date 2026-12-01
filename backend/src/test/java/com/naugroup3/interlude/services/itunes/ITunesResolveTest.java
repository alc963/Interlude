package com.naugroup3.interlude.services.itunes;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.naugroup3.interlude.entities.itunes.ITunesArtist;
import com.naugroup3.interlude.entities.itunes.ITunesCollection;
import com.naugroup3.interlude.entities.itunes.ITunesLookup;
import com.naugroup3.interlude.entities.itunes.ITunesLookupStatus;
import com.naugroup3.interlude.entities.itunes.ITunesTrack;
import com.naugroup3.interlude.entities.itunes.ServiceIdToITunesTrack;
import com.naugroup3.interlude.external.itunes.ITunesEntity;
import com.naugroup3.interlude.services.itunes.ITunes.GenericTrack;
import com.naugroup3.interlude.services.musicanalyzer.MusicAnalyzer;

// lenient: the same lookup method is called with many arguments, and only some are stubbed
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ITunesResolveTest {
    private static final GenericTrack TRACK = new GenericTrack("spotify:track:a", "Song", "Artist", "Album", null, null);

    @Mock private ITunesDatabase database;
    @Mock private MusicAnalyzer analyzer;
    private ITunes itunes;

    @BeforeEach
    void create_itunes() {
        itunes = new ITunes(database, analyzer);
    }

    private void lookup(ITunesEntity type, String query, ITunesLookupStatus status) {
        final ITunesLookup lookup = mock(ITunesLookup.class);
        when(lookup.getStatus()).thenReturn(status);
        when(database.getLookup(type, query)).thenReturn(Optional.of(lookup));
    }

    private void artists(long... ids) {
        final List<ITunesArtist> artists = LongStream.of(ids).mapToObj(id -> {
            final ITunesArtist artist = mock(ITunesArtist.class);
            when(artist.getId()).thenReturn(id);
            return artist;
        }).toList();
        when(database.getArtistsIgnoreCase("Artist")).thenReturn(artists);
    }

    private static ITunesCollection album(long id, String name) {
        final ITunesCollection album = mock(ITunesCollection.class);
        when(album.getId()).thenReturn(id);
        when(album.getName()).thenReturn(name);
        return album;
    }

    private static ITunesTrack track(long id, String name) {
        final ITunesTrack track = mock(ITunesTrack.class);
        when(track.getId()).thenReturn(id);
        when(track.getName()).thenReturn(name);
        return track;
    }

    private void verifyNothingMatched() {
        verify(database, never()).saveServiceIdTrackIdMapping(anyString(), any());
    }

    @Test
    void ignores_incomplete_tracks() {
        itunes.resolve(new GenericTrack(null, "Song", "Artist", "Album", null, null));
        itunes.resolve(new GenericTrack("uri", null, "Artist", "Album", null, null));
        itunes.resolve(new GenericTrack("uri", "Song", null, "Album", null, null));
        itunes.resolve(new GenericTrack("uri", "Song", "Artist", null, null, null));

        verifyNoInteractions(database);
    }

    @Test
    void ignores_tracks_that_are_already_matched() {
        when(database.serviceIdToItunesId("spotify:track:a")).thenReturn(Optional.of(new ServiceIdToITunesTrack("spotify:track:a", 1L)));

        itunes.resolve(TRACK);

        verify(database, never()).getLookup(any(), anyString());
        verifyNothingMatched();
    }

    @Test
    void queues_the_artist_search_in_lower_case() {
        itunes.resolve(TRACK);

        verify(database).queueLookup(ITunesEntity.musicArtist, "artist");
        verify(database, never()).getArtistsIgnoreCase(anyString());
    }

    @Test
    void waits_for_a_pending_artist_search_without_queueing_it_again() {
        lookup(ITunesEntity.musicArtist, "artist", ITunesLookupStatus.pending);

        itunes.resolve(TRACK);

        verify(database, never()).queueLookup(any(), anyString());
        verify(database, never()).getArtistsIgnoreCase(anyString());
    }

    @Test
    void queues_every_missing_album_lookup_at_once() {
        lookup(ITunesEntity.musicArtist, "artist", ITunesLookupStatus.success);
        artists(1, 2, 3);
        lookup(ITunesEntity.album, "2", ITunesLookupStatus.pending);

        itunes.resolve(TRACK);

        verify(database).queueLookup(ITunesEntity.album, "1");
        verify(database, never()).queueLookup(ITunesEntity.album, "2");
        verify(database).queueLookup(ITunesEntity.album, "3");
        verify(database, never()).getArtistAlbums(any());
    }

    @Test
    void queues_song_lookups_only_for_albums_with_the_same_title() {
        lookup(ITunesEntity.musicArtist, "artist", ITunesLookupStatus.success);
        artists(1);
        lookup(ITunesEntity.album, "1", ITunesLookupStatus.success);
        final List<ITunesCollection> albums = List.of(album(10, "Album - Single"), album(11, "Other"), album(12, "Album"));
        when(database.getArtistAlbums(1L)).thenReturn(albums);

        itunes.resolve(TRACK);

        verify(database).queueLookup(ITunesEntity.song, "10");
        verify(database, never()).queueLookup(ITunesEntity.song, "11");
        verify(database).queueLookup(ITunesEntity.song, "12");
        verify(database, never()).getAlbumTracks(any());
    }

    @Test
    void saves_the_first_track_with_the_same_title() {
        lookup(ITunesEntity.musicArtist, "artist", ITunesLookupStatus.success);
        artists(1, 2);
        lookup(ITunesEntity.album, "1", ITunesLookupStatus.failed);
        lookup(ITunesEntity.album, "2", ITunesLookupStatus.success);
        final List<ITunesCollection> albums = List.of(album(10, "Album"));
        when(database.getArtistAlbums(2L)).thenReturn(albums);
        lookup(ITunesEntity.song, "10", ITunesLookupStatus.success);
        final List<ITunesTrack> tracks = List.of(track(100, "Intro"), track(101, "Song (feat. Someone)"));
        when(database.getAlbumTracks(10L)).thenReturn(tracks);

        itunes.resolve(TRACK);

        verify(database).saveServiceIdTrackIdMapping("spotify:track:a", 101L);
        verify(database, never()).queueLookup(any(), anyString());
    }

    @Test
    void saves_nothing_when_no_title_matches() {
        lookup(ITunesEntity.musicArtist, "artist", ITunesLookupStatus.success);
        artists(1);
        lookup(ITunesEntity.album, "1", ITunesLookupStatus.success);
        final List<ITunesCollection> albums = List.of(album(10, "Album"));
        when(database.getArtistAlbums(1L)).thenReturn(albums);
        lookup(ITunesEntity.song, "10", ITunesLookupStatus.success);
        final List<ITunesTrack> tracks = List.of(track(100, "Intro"));
        when(database.getAlbumTracks(10L)).thenReturn(tracks);

        itunes.resolve(TRACK);

        verifyNothingMatched();
    }
}
