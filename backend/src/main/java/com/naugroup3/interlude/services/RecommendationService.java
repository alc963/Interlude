package com.naugroup3.interlude.services;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.naugroup3.interlude.responses.RecommendedTrack;
import com.naugroup3.interlude.entities.itunes.ITunesTrack;
import com.naugroup3.interlude.repositories.itunes.AnalyzedTrack;
import com.naugroup3.interlude.repositories.itunes.ITunesTrackRepository;
import com.naugroup3.interlude.repositories.itunes.ServiceIdToITunesTrackRepo;
import com.naugroup3.interlude.repositories.spotify.SpotifyCurrentlyPlayingRepository;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository;
import com.naugroup3.interlude.services.itunes.ITunes;

@Service
public class RecommendationService {
    private static final int HISTORY_SIZE = 200;
    private static final int CURRENTLY_PLAYING_WEIGHT = 3;

    private record Scored(AnalyzedTrack analyzed, double score) {}

    private final SpotifyRecentlyPlayedRepository recently_played_repo;
    private final SpotifyCurrentlyPlayingRepository currently_playing_repo;
    private final ServiceIdToITunesTrackRepo service_id_repo;
    private final ITunesTrackRepository track_repo;

    public RecommendationService(SpotifyRecentlyPlayedRepository recently_played_repo, SpotifyCurrentlyPlayingRepository currently_playing_repo,
            ServiceIdToITunesTrackRepo service_id_repo, ITunesTrackRepository track_repo) {
        this.recently_played_repo = recently_played_repo;
        this.currently_playing_repo = currently_playing_repo;
        this.service_id_repo = service_id_repo;
        this.track_repo = track_repo;
    }

    @Transactional(readOnly = true)
    public List<RecommendedTrack> recommend(Long user_id, int limit) {
        final List<String> seed_uris = seedUris(user_id);
        if(seed_uris.isEmpty()) return List.of();

        final Map<String, Long> uri_to_track_id = matchedTrackIds(seed_uris);
        if(uri_to_track_id.isEmpty()) return List.of();

        final List<AnalyzedTrack> seeds = analyzedSeeds(seed_uris, uri_to_track_id);
        if(seeds.isEmpty()) return List.of();

        final RecommendationScorer scorer = new RecommendationScorer(seeds);
        return unheardCandidates(seeds, uri_to_track_id.values()).stream()
            .map(candidate -> new Scored(candidate, scorer.score(candidate)))
            .sorted(Comparator.comparingDouble(Scored::score).reversed())
            .limit(limit)
            .map(RecommendationService::toRecommendedTrack)
            .toList();
    }

    // recent plays, plus the current track repeated so it counts more
    private List<String> seedUris(Long user_id) {
        final List<String> seed_uris = new ArrayList<>(
            recently_played_repo.findRecentTrackUris(user_id, PageRequest.of(0, HISTORY_SIZE))
        );
        currently_playing_repo.findById(user_id).ifPresent(now -> {
            for(int i = 0; i < CURRENTLY_PLAYING_WEIGHT; i++) seed_uris.add(now.getTrack_uri());
        });
        return seed_uris;
    }

    private Map<String, Long> matchedTrackIds(List<String> uris) {
        final Map<String, Long> uri_to_track_id = new HashMap<>();
        service_id_repo.findAllById(new HashSet<>(uris))
            .forEach(mapping -> uri_to_track_id.put(mapping.getService_id(), mapping.getTrack_id()));
        return uri_to_track_id;
    }

    // keeps repeats, so tracks played more often weigh more
    private List<AnalyzedTrack> analyzedSeeds(List<String> seed_uris, Map<String, Long> uri_to_track_id) {
        final Map<Long, AnalyzedTrack> analyzed = new HashMap<>();
        track_repo.findAnalyzedTracks(uri_to_track_id.values()).forEach(found -> analyzed.put(found.track().getId(), found));
        return seed_uris.stream()
            .map(uri_to_track_id::get)
            .filter(id -> id != null && analyzed.containsKey(id))
            .map(analyzed::get)
            .toList();
    }

    // leaves out heard tracks, and other releases of the same song
    private List<AnalyzedTrack> unheardCandidates(List<AnalyzedTrack> seeds, Collection<Long> heard_ids) {
        final Set<String> seen_songs = new HashSet<>(seeds.stream().map(seed -> songKey(seed.track())).toList());
        return track_repo.findAnalyzedTracksExcluding(new HashSet<>(heard_ids)).stream()
            .filter(candidate -> seen_songs.add(songKey(candidate.track())))
            .toList();
    }

    private static String songKey(ITunesTrack track) {
        if(track.getName() == null) return "id:" + track.getId();
        return track.getArtist_id() + ":" + ITunes.normalizeTitle(track.getName());
    }

    private static RecommendedTrack toRecommendedTrack(Scored scored) {
        final ITunesTrack track = scored.analyzed().track();
        return new RecommendedTrack(
            track.getId(),
            track.getName(),
            track.getArtist() == null ? null : track.getArtist().getName(),
            track.getCollection() == null ? null : track.getCollection().getCleanedName(),
            track.getPrimary_genre_name(),
            scored.analyzed().mood().getMood(),
            track.getArtwork_url_100(),
            track.getPreview_url(),
            track.getView_url(),
            scored.score());
    }
}
