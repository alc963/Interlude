package com.naugroup3.interlude.services.ITunes;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.naugroup3.interlude.models.itunes.ITunesArtist;
import com.naugroup3.interlude.models.itunes.ITunesCollection;
import com.naugroup3.interlude.models.itunes.ITunesEntity;
import com.naugroup3.interlude.models.itunes.ITunesLookup;
import com.naugroup3.interlude.models.itunes.ITunesTrack;
import com.naugroup3.interlude.models.itunes.ServiceIdToITunesTrack;
import com.naugroup3.interlude.repositories.itunes.ITunesArtistRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesCollectionRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesLookupRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesTrackRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesTrackSampleMoodRepository;
import com.naugroup3.interlude.repositories.itunes.ServiceIdToITunesTrackRepo;
import com.naugroup3.interlude.repositories.itunes.ServiceIdToITunesTrackRepo.UnmatchedTrack;

@Service
public class ITunesDatabase {
    private ServiceIdToITunesTrackRepo service_id_to_itunes_track_repo;
    private ITunesTrackSampleMoodRepository sample_mood_repo;
    private ITunesTrackRepository track_repo;
    private ITunesCollectionRepository collection_repo;
    private ITunesArtistRepository artist_repo;
    private ITunesLookupRepository lookup_repo;

    public ITunesDatabase(ITunesTrackRepository track_repo, ITunesCollectionRepository collection_repo, ITunesArtistRepository artist_repo,
            ServiceIdToITunesTrackRepo service_id_to_itunes_track_repo, ITunesTrackSampleMoodRepository sample_mood_repo,
            ITunesLookupRepository lookup_repo) {
        this.track_repo = track_repo;
        this.collection_repo = collection_repo;
        this.artist_repo = artist_repo;
        this.service_id_to_itunes_track_repo = service_id_to_itunes_track_repo;
        this.sample_mood_repo = sample_mood_repo;
        this.lookup_repo = lookup_repo;
    }

    public void save_artist(ITunesArtist artist) {
        this.artist_repo.save(artist);
    }
    public void save_album(ITunesCollection collection) {
        this.collection_repo.save(collection);
    }
    public void save_track(ITunesTrack track) { 
        this.track_repo.save(track);
    }
    public void save_service_id_track_id_mapping(ServiceIdToITunesTrack mapping) { 
        this.service_id_to_itunes_track_repo.save(mapping);
    }
    public void save_service_id_track_id_mapping(String service_id, Long track_id) { 
        this.save_service_id_track_id_mapping(new ServiceIdToITunesTrack(service_id, track_id));
    }

    public List<ITunesArtist> get_artists(String name) {
        return artist_repo.findByName(name);
    }

    public List<ITunesArtist> get_artists_ignore_case(String name) {
        return artist_repo.findByNameIgnoreCase(name);
    }

    public List<ITunesCollection> get_artist_albums(Long artist_id) {
        return collection_repo.findByArtist_id(artist_id);
    }

    public Optional<ITunesCollection> get_artist_album(Long artist_id, String album) {
        return collection_repo.findByArtist_idAndCleanedName(artist_id, album);
    }

    public List<ITunesTrack> get_album_tracks(Long collection_id) {
        return track_repo.findByCollection_id(collection_id);
    }

    public Optional<ITunesTrack> get_album_track(Long collection_id, String track) {
        return track_repo.findByCollection_idAndName(collection_id, track);
    }

    public Optional<ServiceIdToITunesTrack> service_id_to_itunes_id(String service_id) {
        return service_id_to_itunes_track_repo.findById(service_id);
    }

    public Boolean is_track_processed(Long track_id) {
        return sample_mood_repo.existsById(track_id);
    }

    public List<ITunesTrack> unprocessed_track() {
        return track_repo.find_unprocessed_tracks();
    }

    public List<UnmatchedTrack> unmatched_spotify_tracks() {
        return service_id_to_itunes_track_repo.find_unmatched_spotify_tracks();
    }

    public Optional<ITunesLookup> get_lookup(ITunesEntity entity_type, String query) {
        return lookup_repo.find_lookup(entity_type, query);
    }
    public void queue_lookup(ITunesEntity entity_type, String query) {
        lookup_repo.insert_if_absent(entity_type.name(), query);
    }
    public Optional<ITunesLookup> next_due_lookup() {
        return lookup_repo.find_next_track_due();
    }
    public void save_lookup(ITunesLookup lookup) {
        lookup_repo.save(lookup);
    }
}
