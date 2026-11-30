package com.naugroup3.interlude.services.ITunes;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.naugroup3.interlude.models.itunes.ITunesArtist;
import com.naugroup3.interlude.models.itunes.ITunesCollection;
import com.naugroup3.interlude.models.itunes.ITunesEntity;
import com.naugroup3.interlude.models.itunes.ITunesLookup;
import com.naugroup3.interlude.models.itunes.ITunesLookupStatus;
import com.naugroup3.interlude.models.itunes.ITunesTrack;
import com.naugroup3.interlude.models.spotify.SpotifyTrack;
import com.naugroup3.interlude.models.spotify.SpotifyTracksFetchedEvent;
import com.naugroup3.interlude.services.MusicAnalyzer.MusicAnalyzer;
import com.naugroup3.interlude.utils.Expected;

import lombok.extern.slf4j.Slf4j;

/*
 * Matches Spotify tracks to iTunes tracks in three steps, each one an itunes_lookups row:
 *   musicArtist: search the artist name -> itunes_artist
 *   album:       albums of each artist with that name -> itunes_collection
 *   song:        tracks of each album with a matching name -> itunes_track
 * resolve() only reads stored data and queues whichever lookup it is missing; run_next_lookup() works
 * through the queue one request at a time. Everything lives in the database so restarts lose nothing.
 */
@Slf4j
@Service
public class ITunes {
    public static record GenericTrack(String service_uri, String title, String artist, String album, Long duration_milliseconds, Boolean explicit){}

    private static final int MAX_LOOKUP_ATTEMPTS = 5;
    private static final Duration MAX_RETRY_DELAY = Duration.ofHours(1);

    private final ITunesDatabase database;
    private final ITunesProxy proxy;
    private final MusicAnalyzer analyzer;

    public ITunes(ITunesDatabase database, MusicAnalyzer analyzer) {
        this.database = database;
        this.proxy = new ITunesProxy(database);
        this.analyzer = analyzer;
    }

    public void enqueue_all_unprocessed_tracks() {
        this.database.unprocessed_track().forEach(analyzer::enqueue);
    }

    @EventListener
    public void on_spotify_tracks_fetched(SpotifyTracksFetchedEvent event) {
        event.tracks().forEach(track -> resolve(to_generic_track(track)));
    }

    @Scheduled(initialDelayString = "${itunes.resolve.initial-delay-ms:15000}", fixedDelayString = "${itunes.resolve.interval-ms:30000}")
    public void resolve_unmatched_tracks() {
        database.unmatched_spotify_tracks().forEach(track -> resolve(
            new GenericTrack(track.getTrackUri(), track.getTrackName(), track.getArtistName(), track.getAlbumName(), null, null)));
    }

    @Scheduled(initialDelayString = "${itunes.lookup.initial-delay-ms:10000}", fixedDelayString = "${itunes.lookup.interval-ms:3000}")
    public void run_next_lookup() {
        final Optional<ITunesLookup> next = database.next_due_lookup();
        if(next.isEmpty()) return;
        final ITunesLookup lookup = next.get();

        final Expected<? extends List<?>, HttpResponse<String>> result = switch(lookup.getEntity_type()) {
            case musicArtist -> proxy.search_artists(lookup.getQuery());
            case album -> proxy.artist_albums(Long.parseLong(lookup.getQuery()));
            case song -> proxy.album_tracks(Long.parseLong(lookup.getQuery()));
        };

        final Instant now = Instant.now();
        if(result.has_value()) {
            lookup.succeed(now);
            if(lookup.getEntity_type() == ITunesEntity.song) {
                result.value().forEach(track -> analyzer.enqueue((ITunesTrack)track));
            }
        } else {
            lookup.retry_later(now, now.plus(retry_delay(result.error(), lookup.getAttempts())), MAX_LOOKUP_ATTEMPTS);
            log.warn("iTunes {} lookup for '{}' failed (attempt {}, status {})", lookup.getEntity_type(), lookup.getQuery(),
                lookup.getAttempts(), result.error() == null ? "no response" : result.error().statusCode());
        }
        database.save_lookup(lookup);
    }

    public void resolve(GenericTrack track) {
        if(track.service_uri() == null || track.title() == null || track.artist() == null || track.album() == null) return;
        if(database.service_id_to_itunes_id(track.service_uri()).isPresent()) return;

        if(!lookup_finished(ITunesEntity.musicArtist, track.artist().toLowerCase(Locale.ROOT))) return;
        final List<ITunesArtist> artists = database.get_artists_ignore_case(track.artist());

        boolean waiting = false;
        for(ITunesArtist artist : artists) {
            if(!lookup_finished(ITunesEntity.album, artist.getId().toString())) waiting = true;
        }
        if(waiting) return;

        final List<ITunesCollection> albums = artists.stream()
            .flatMap(artist -> database.get_artist_albums(artist.getId()).stream())
            .filter(album -> same_title(album.getName(), track.album()))
            .toList();
        for(ITunesCollection album : albums) {
            if(!lookup_finished(ITunesEntity.song, album.getId().toString())) waiting = true;
        }
        if(waiting) return;

        albums.stream()
            .flatMap(album -> database.get_album_tracks(album.getId()).stream())
            .filter(itunes_track -> same_title(itunes_track.getName(), track.title()))
            .findFirst()
            .ifPresent(found -> database.save_service_id_track_id_mapping(track.service_uri(), found.getId()));
    }

    private boolean lookup_finished(ITunesEntity entity_type, String query) {
        final Optional<ITunesLookup> lookup = database.get_lookup(entity_type, query);
        if(lookup.isEmpty()) {
            database.queue_lookup(entity_type, query);
            return false;
        }
        return lookup.get().getStatus() != ITunesLookupStatus.pending;
    }

    private static Duration retry_delay(HttpResponse<String> response, int attempts) {
        if(response != null) {
            final OptionalLong retry_after = response.headers().firstValueAsLong("Retry-After");
            if(retry_after.isPresent()) return Duration.ofSeconds(retry_after.getAsLong());
        }
        final Duration backoff = Duration.ofMinutes(1L << Math.min(attempts - 1, 10));
        return backoff.compareTo(MAX_RETRY_DELAY) > 0 ? MAX_RETRY_DELAY : backoff;
    }

    private static boolean same_title(String itunes_title, String spotify_title) {
        final String itunes = normalize_title(itunes_title);
        return !itunes.isEmpty() && itunes.equals(normalize_title(spotify_title));
    }

    public static String normalize_title(String title) {
        if(title == null) return "";
        String cleaned = title.toLowerCase(Locale.ROOT)
            .replace(" - single", "").replace(" - ep", "").replace(" - album", "");
        final int subtitle = cleaned.indexOf(" : ");
        if(subtitle >= 0) cleaned = cleaned.substring(0, subtitle);
        return cleaned
            .replaceAll("[(\\[][^)\\]]*[)\\]]", " ")
            .replaceAll("[^\\p{L}\\p{N}]+", " ")
            .trim();
    }

    private static GenericTrack to_generic_track(SpotifyTrack track) {
        final String artist = track.artists() == null || track.artists().isEmpty() ? null : track.artists().get(0).name();
        final String album = track.album() == null ? null : track.album().name();
        final Long duration = track.durationMs() == null ? null : track.durationMs().longValue();
        return new GenericTrack(track.uri(), track.name(), artist, album, duration, track.explicit());
    }
}
