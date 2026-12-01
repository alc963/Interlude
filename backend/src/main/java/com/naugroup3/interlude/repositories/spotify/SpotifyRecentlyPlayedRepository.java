package com.naugroup3.interlude.repositories.spotify;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import com.naugroup3.interlude.entities.spotify.SpotifyRecentlyPlayed;

public interface SpotifyRecentlyPlayedRepository extends JpaRepository<SpotifyRecentlyPlayed, Long> {
    @Query("SELECT MAX(p.played_at) FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1")
    Optional<Instant> find_latest_played_at(Long user_id);

    @Query("SELECT p.track_uri FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 ORDER BY p.played_at DESC")
    List<String> find_recent_track_uris(Long user_id, Pageable page);

    @Query("SELECT DISTINCT p.track_uri FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 AND p.album_image_url IS NULL AND p.track_uri LIKE 'spotify:track:%'")
    List<String> find_track_uris_missing_album_image(Long user_id, Pageable page);

    @Modifying
    @Query("UPDATE SpotifyRecentlyPlayed p SET p.album_image_url = ?3 WHERE p.user_id = ?1 AND p.track_uri = ?2 AND p.album_image_url IS NULL")
    int fill_album_image(Long user_id, String track_uri, String album_image_url);

    @Query("SELECT DISTINCT p.artist_uri FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 AND p.artist_uri IS NOT NULL AND p.artist_uri NOT IN (SELECT a.artist_uri FROM SpotifyArtistImage a)")
    List<String> find_artist_uris_missing_image(Long user_id, Pageable page);

    interface TrackPlays {
        String getTrackUri();
        String getTrackName();
        String getArtistUri();
        String getArtistName();
        String getAlbumName();
        String getAlbumImageUrl();
        Integer getDurationMs();
        long getPlayCount();
    }

    interface ArtistPlays {
        String getArtistUri();
        String getArtistName();
        String getArtistImageUrl();
        long getPlayCount();
    }

    interface AlbumPlays {
        String getAlbumUri();
        String getAlbumName();
        String getAlbumImageUrl();
        String getArtistUri();
        String getArtistName();
        long getPlayCount();
    }

    interface GenrePlays {
        String getGenre();
        long getPlayCount();
    }

    interface MoodPlays {
        String getMood();
        long getPlayCount();
    }

    @Query("SELECT p.track_uri AS trackUri, MAX(p.track_name) AS trackName, MAX(p.artist_uri) AS artistUri, MAX(p.artist_name) AS artistName, MAX(p.album_name) AS albumName, MAX(p.album_image_url) AS albumImageUrl, MAX(p.duration_ms) AS durationMs, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 GROUP BY p.track_uri ORDER BY COUNT(p) DESC, MAX(p.played_at) DESC")
    List<TrackPlays> find_top_tracks(Long user_id, Pageable page);

    @Query("SELECT t.primary_genre_name AS genre, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p JOIN ServiceIdToITunesTrack m ON m.service_id = p.track_uri JOIN ITunesTrack t ON t.id = m.track_id WHERE p.user_id = ?1 AND t.primary_genre_name IS NOT NULL GROUP BY t.primary_genre_name ORDER BY COUNT(p) DESC")
    List<GenrePlays> find_top_genres(Long user_id);

    @Query("SELECT sm.mood AS mood, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p JOIN ServiceIdToITunesTrack m ON m.service_id = p.track_uri JOIN ITunesTrackSampleMood sm ON sm.id = m.track_id WHERE p.user_id = ?1 AND sm.mood IS NOT NULL GROUP BY sm.mood ORDER BY COUNT(p) DESC")
    List<MoodPlays> find_top_moods(Long user_id);

    @Query("SELECT p.track_uri AS trackUri, MAX(p.track_name) AS trackName, MAX(p.artist_uri) AS artistUri, MAX(p.artist_name) AS artistName, MAX(p.album_name) AS albumName, MAX(p.album_image_url) AS albumImageUrl, MAX(p.duration_ms) AS durationMs, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 AND p.artist_uri = ?2 GROUP BY p.track_uri ORDER BY COUNT(p) DESC, MAX(p.played_at) DESC")
    List<TrackPlays> find_top_tracks_by_artist(Long user_id, String artist_uri, Pageable page);

    @Query("SELECT p.artist_uri AS artistUri, MAX(p.artist_name) AS artistName, MAX(a.image_url) AS artistImageUrl, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p LEFT JOIN SpotifyArtistImage a ON a.artist_uri = p.artist_uri WHERE p.user_id = ?1 AND p.artist_uri IS NOT NULL GROUP BY p.artist_uri ORDER BY COUNT(p) DESC, MAX(p.played_at) DESC")
    List<ArtistPlays> find_top_artists(Long user_id, Pageable page);

    @Query("SELECT p.album_uri AS albumUri, MAX(p.album_name) AS albumName, MAX(p.album_image_url) AS albumImageUrl, MAX(p.artist_uri) AS artistUri, MAX(p.artist_name) AS artistName, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 AND p.album_uri IS NOT NULL GROUP BY p.album_uri ORDER BY COUNT(p) DESC, MAX(p.played_at) DESC")
    List<AlbumPlays> find_top_albums(Long user_id, Pageable page);

    @Query("SELECT p.album_uri AS albumUri, MAX(p.album_name) AS albumName, MAX(p.album_image_url) AS albumImageUrl, MAX(p.artist_uri) AS artistUri, MAX(p.artist_name) AS artistName, COUNT(p) AS playCount FROM SpotifyRecentlyPlayed p WHERE p.user_id = ?1 AND p.artist_uri = ?2 AND p.album_uri IS NOT NULL GROUP BY p.album_uri ORDER BY COUNT(p) DESC, MAX(p.played_at) DESC")
    List<AlbumPlays> find_top_albums_by_artist(Long user_id, String artist_uri, Pageable page);
}
