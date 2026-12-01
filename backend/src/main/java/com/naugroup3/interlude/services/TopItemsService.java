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
    public List<TopTrack> topTracks(Long user_id, int limit) {
        return toTopTracks(recently_played_repo.findTopTracks(user_id, PageRequest.of(0, limit)));
    }

    @Transactional(readOnly = true)
    public List<TopArtist> topArtists(Long user_id, int limit) {
        final List<ArtistPlays> plays = recently_played_repo.findTopArtists(user_id, PageRequest.of(0, limit));
        return plays.stream()
            .map(p -> new TopArtist(p.getArtistUri(), p.getArtistName(), p.getArtistImageUrl(), p.getPlayCount()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TopAlbum> topAlbums(Long user_id, int limit) {
        return toTopAlbums(recently_played_repo.findTopAlbums(user_id, PageRequest.of(0, limit)));
    }

    @Transactional(readOnly = true)
    public List<TopGenre> topGenres(Long user_id) {
        return recently_played_repo.findTopGenres(user_id).stream()
            .map(p -> new TopGenre(p.getGenre(), p.getPlayCount()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TopMood> topMoods(Long user_id) {
        return recently_played_repo.findTopMoods(user_id).stream()
            .map(p -> new TopMood(p.getMood(), p.getPlayCount()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<TopArtistWithSummary> topArtistSummaries(Long user_id, int limit, int summary_limit) {
        final PageRequest summary_page = PageRequest.of(0, summary_limit);
        return topArtists(user_id, limit).stream()
            .map(artist -> new TopArtistWithSummary(
                artist,
                toTopTracks(recently_played_repo.findTopTracksByArtist(user_id, artist.id(), summary_page)),
                toTopAlbums(recently_played_repo.findTopAlbumsByArtist(user_id, artist.id(), summary_page))))
            .toList();
    }

    private List<TopTrack> toTopTracks(List<TrackPlays> plays) {
        final List<TopTrack> tracks = new ArrayList<>();
        for(TrackPlays p : plays) {
            tracks.add(new TopTrack(
                p.getTrackUri(),
                p.getTrackName(),
                artistRefs(p.getArtistUri(), p.getArtistName()),
                p.getAlbumName(),
                p.getDurationMs() == null ? null : p.getDurationMs() / 1000,
                p.getPlayCount(),
                tracks.size() + 1,
                p.getAlbumImageUrl()));
        }
        return tracks;
    }

    private List<TopAlbum> toTopAlbums(List<AlbumPlays> plays) {
        return plays.stream()
            .map(p -> new TopAlbum(p.getAlbumUri(), p.getAlbumName(), artistRefs(p.getArtistUri(), p.getArtistName()),
                p.getAlbumImageUrl(), p.getPlayCount()))
            .toList();
    }

    private static List<TopArtistRef> artistRefs(String artist_uri, String artist_name) {
        return artist_name == null ? List.of() : List.of(new TopArtistRef(artist_uri, artist_name));
    }
}
