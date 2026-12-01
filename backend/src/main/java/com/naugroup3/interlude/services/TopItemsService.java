package com.naugroup3.interlude.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naugroup3.interlude.responses.top.TopAlbum;
import com.naugroup3.interlude.responses.top.TopArtist;
import com.naugroup3.interlude.responses.top.TopArtistWithSummary;
import com.naugroup3.interlude.responses.top.TopArtistRef;
import com.naugroup3.interlude.responses.top.TopGenre;
import com.naugroup3.interlude.responses.top.TopMood;
import com.naugroup3.interlude.responses.top.TopTrack;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.AlbumPlays;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.ArtistPlays;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.TrackPlays;

@Service
public class TopItemsService {
    private final SpotifyRecentlyPlayedRepository recently_played_repo;

    public TopItemsService(SpotifyRecentlyPlayedRepository recently_played_repo) {
        this.recently_played_repo = recently_played_repo;
    }

    @Transactional(readOnly = true)
    public List<TopTrack> top_tracks(Long user_id, int limit) {
        return to_top_tracks(recently_played_repo.find_top_tracks(user_id, PageRequest.of(0, limit)));
    }

    @Transactional(readOnly = true)
    public List<TopArtist> top_artists(Long user_id, int limit) {
        final List<ArtistPlays> plays = recently_played_repo.find_top_artists(user_id, PageRequest.of(0, limit));
        return plays.stream()
            .map(p -> new TopArtist(p.getArtistUri(), p.getArtistName(), p.getArtistImageUrl(), p.getPlayCount()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TopAlbum> top_albums(Long user_id, int limit) {
        return to_top_albums(recently_played_repo.find_top_albums(user_id, PageRequest.of(0, limit)));
    }

    @Transactional(readOnly = true)
    public List<TopGenre> top_genres(Long user_id) {
        return recently_played_repo.find_top_genres(user_id).stream()
            .map(p -> new TopGenre(p.getGenre(), p.getPlayCount()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TopMood> top_moods(Long user_id) {
        return recently_played_repo.find_top_moods(user_id).stream()
            .map(p -> new TopMood(p.getMood(), p.getPlayCount()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TopArtistWithSummary> top_artist_summaries(Long user_id, int limit, int summary_limit) {
        final PageRequest summary_page = PageRequest.of(0, summary_limit);
        return top_artists(user_id, limit).stream()
            .map(artist -> new TopArtistWithSummary(
                artist,
                to_top_tracks(recently_played_repo.find_top_tracks_by_artist(user_id, artist.id(), summary_page)),
                to_top_albums(recently_played_repo.find_top_albums_by_artist(user_id, artist.id(), summary_page))))
            .toList();
    }

    private List<TopTrack> to_top_tracks(List<TrackPlays> plays) {
        final List<TopTrack> tracks = new ArrayList<>();
        for(TrackPlays p : plays) {
            tracks.add(new TopTrack(
                p.getTrackUri(),
                p.getTrackName(),
                artist_refs(p.getArtistUri(), p.getArtistName()),
                p.getAlbumName(),
                p.getDurationMs() == null ? null : p.getDurationMs() / 1000,
                p.getPlayCount(),
                tracks.size() + 1,
                p.getAlbumImageUrl()));
        }
        return tracks;
    }

    private List<TopAlbum> to_top_albums(List<AlbumPlays> plays) {
        return plays.stream()
            .map(p -> new TopAlbum(p.getAlbumUri(), p.getAlbumName(), artist_refs(p.getArtistUri(), p.getArtistName()),
                p.getAlbumImageUrl(), p.getPlayCount()))
            .toList();
    }

    private static List<TopArtistRef> artist_refs(String artist_uri, String artist_name) {
        return artist_name == null ? List.of() : List.of(new TopArtistRef(artist_uri, artist_name));
    }
}
