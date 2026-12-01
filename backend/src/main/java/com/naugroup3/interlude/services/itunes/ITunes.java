package com.naugroup3.interlude.services.itunes;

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

import com.naugroup3.interlude.entities.itunes.ITunesArtist;
import com.naugroup3.interlude.entities.itunes.ITunesCollection;
import com.naugroup3.interlude.external.itunes.ITunesEntity;
import com.naugroup3.interlude.entities.itunes.ITunesLookup;
import com.naugroup3.interlude.entities.itunes.ITunesLookupStatus;
import com.naugroup3.interlude.entities.itunes.ITunesTrack;
import com.naugroup3.interlude.external.spotify.SpotifyTrack;
import com.naugroup3.interlude.events.SpotifyTracksFetchedEvent;
import com.naugroup3.interlude.services.musicanalyzer.MusicAnalyzer;
import com.naugroup3.interlude.utils.Expected;

import lombok.extern.slf4j.Slf4j;

/*
 * Matches Spotify tracks to iTunes tracks in three steps, each one an itunes_lookups row:
 *   musicArtist: search the artist name -> itunes_artist
 *   album:       albums of each artist with that name -> itunes_collection
 *   song:        tracks of each album with a matching name -> itunes_track
 * resolve() only reads stored data and queues whichever lookup it is missing; runNextLookup() works
 * through the queue one request at a time. Everything lives in the database so restarts lose nothing.
 */
@Slf4j
@Service
public class ITunes {
    public static record GenericTrack(String serviceUri, String title, String artist, String album, Long durationMilliseconds, Boolean explicit){}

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

    @EventListener
    public void onSpotifyTracksFetched(SpotifyTracksFetchedEvent event) {
        event.tracks().forEach(track -> resolve(toGenericTrack(track)));
    }

    @Scheduled(initialDelayString = "${itunes.resolve.initial-delay-ms:15000}", fixedDelayString = "${itunes.resolve.interval-ms:30000}")
    public void resolveUnmatchedTracks() {
        database.unmatchedSpotifyTracks().forEach(track -> resolve(
            new GenericTrack(track.getTrackUri(), track.getTrackName(), track.getArtistName(), track.getAlbumName(), null, null)));
    }

    @Scheduled(initialDelayString = "${itunes.lookup.initial-delay-ms:10000}", fixedDelayString = "${itunes.lookup.interval-ms:3000}")
    public void runNextLookup() {
        final Optional<ITunesLookup> next = database.nextDueLookup();
        if(next.isEmpty()) return;
        final ITunesLookup lookup = next.get();

        final Expected<? extends List<?>, HttpResponse<String>> result = switch(lookup.getEntity_type()) {
            case musicArtist -> proxy.searchArtists(lookup.getQuery());
            case album -> proxy.artistAlbums(Long.parseLong(lookup.getQuery()));
            case song -> proxy.albumTracks(Long.parseLong(lookup.getQuery()));
        };

        final Instant now = Instant.now();
        if(result.hasValue()) {
            lookup.succeed(now);
            if(lookup.getEntity_type() == ITunesEntity.song) {
                result.value().forEach(track -> analyzer.enqueue((ITunesTrack)track));
            }
        } else {
            lookup.retryLater(now, now.plus(retryDelay(result.error(), lookup.getAttempts())), MAX_LOOKUP_ATTEMPTS);
            log.warn("iTunes {} lookup for '{}' failed (attempt {}, status {})", lookup.getEntity_type(), lookup.getQuery(),
                lookup.getAttempts(), result.error() == null ? "no response" : result.error().statusCode());
        }
        database.saveLookup(lookup);
    }

    public void resolve(GenericTrack track) {
        if(!isComplete(track) || isMatched(track)) return;

        if(!artistsReady(track.artist())) return;
        final List<ITunesArtist> artists = database.getArtistsIgnoreCase(track.artist());

        if(!albumsReady(artists)) return;
        final List<ITunesCollection> albums = findAlbums(artists, track.album());

        if(!tracksReady(albums)) return;
        findTrack(albums, track.title())
            .ifPresent(found -> database.saveServiceIdTrackIdMapping(track.serviceUri(), found.getId()));
    }

    private static boolean isComplete(GenericTrack track) {
        return track.serviceUri() != null && track.title() != null && track.artist() != null && track.album() != null;
    }

    private boolean isMatched(GenericTrack track) {
        return database.serviceIdToItunesId(track.serviceUri()).isPresent();
    }

    private boolean artistsReady(String artist) {
        return finishedOrQueued(ITunesEntity.musicArtist, List.of(artist.toLowerCase(Locale.ROOT)));
    }

    private boolean albumsReady(List<ITunesArtist> artists) {
        return finishedOrQueued(ITunesEntity.album, artists.stream().map(artist -> artist.getId().toString()).toList());
    }

    private boolean tracksReady(List<ITunesCollection> albums) {
        return finishedOrQueued(ITunesEntity.song, albums.stream().map(album -> album.getId().toString()).toList());
    }

    private List<ITunesCollection> findAlbums(List<ITunesArtist> artists, String name) {
        return artists.stream()
            .flatMap(artist -> database.getArtistAlbums(artist.getId()).stream())
            .filter(album -> sameTitle(album.getName(), name))
            .toList();
    }

    private Optional<ITunesTrack> findTrack(List<ITunesCollection> albums, String title) {
        return albums.stream()
            .flatMap(album -> database.getAlbumTracks(album.getId()).stream())
            .filter(track -> sameTitle(track.getName(), title))
            .findFirst();
    }

    // true once every lookup has finished; queues all the missing ones rather than stopping at the first
    private boolean finishedOrQueued(ITunesEntity entity_type, List<String> queries) {
        boolean all_finished = true;
        for(String query : queries) {
            final Optional<ITunesLookup> lookup = database.getLookup(entity_type, query);
            if(lookup.isEmpty()) database.queueLookup(entity_type, query);
            if(lookup.isEmpty() || lookup.get().getStatus() == ITunesLookupStatus.pending) all_finished = false;
        }
        return all_finished;
    }

    private static Duration retryDelay(HttpResponse<String> response, int attempts) {
        if(response != null) {
            final OptionalLong retry_after = response.headers().firstValueAsLong("Retry-After");
            if(retry_after.isPresent()) return Duration.ofSeconds(retry_after.getAsLong());
        }
        final Duration backoff = Duration.ofMinutes(1L << Math.min(attempts - 1, 10));
        return backoff.compareTo(MAX_RETRY_DELAY) > 0 ? MAX_RETRY_DELAY : backoff;
    }

    private static boolean sameTitle(String itunes_title, String spotify_title) {
        final String itunes = normalizeTitle(itunes_title);
        return !itunes.isEmpty() && itunes.equals(normalizeTitle(spotify_title));
    }

    public static String normalizeTitle(String title) {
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

    private static GenericTrack toGenericTrack(SpotifyTrack track) {
        final String artist = track.artists() == null || track.artists().isEmpty() ? null : track.artists().get(0).name();
        final String album = track.album() == null ? null : track.album().name();
        final Long duration = track.durationMs() == null ? null : track.durationMs().longValue();
        return new GenericTrack(track.uri(), track.name(), artist, album, duration, track.explicit());
    }
}
