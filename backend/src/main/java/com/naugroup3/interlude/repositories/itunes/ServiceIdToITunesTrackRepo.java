package com.naugroup3.interlude.repositories.itunes;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.naugroup3.interlude.models.itunes.ServiceIdToITunesTrack;

public interface ServiceIdToITunesTrackRepo extends JpaRepository<ServiceIdToITunesTrack, String>  {
    interface ServiceIdArtwork {
        String getServiceId();
        String getArtworkUrl();
    }

    @Query("SELECT m.service_id AS serviceId, t.artwork_url_100 AS artworkUrl FROM ServiceIdToITunesTrack m JOIN ITunesTrack t ON t.id = m.track_id WHERE m.service_id IN ?1 AND t.artwork_url_100 IS NOT NULL")
    List<ServiceIdArtwork> find_artwork(Collection<String> service_ids);

    interface UnmatchedTrack {
        String getTrackUri();
        String getTrackName();
        String getArtistName();
        String getAlbumName();
    }

    @Query(value = """
        SELECT DISTINCT ON (s.track_uri) s.track_uri AS trackUri, s.track_name AS trackName, s.artist_name AS artistName, s.album_name AS albumName
        FROM (
            SELECT track_uri, track_name, artist_name, album_name FROM spotify_recently_played
            UNION ALL
            SELECT track_uri, track_name, artist_name, album_name FROM spotify_currently_playing
        ) s
        WHERE s.artist_name IS NOT NULL AND s.album_name IS NOT NULL
            AND NOT EXISTS (SELECT 1 FROM itunes_service_id_to_itunes_track m WHERE m.service_id = s.track_uri)
        """, nativeQuery = true)
    List<UnmatchedTrack> find_unmatched_spotify_tracks();
}
