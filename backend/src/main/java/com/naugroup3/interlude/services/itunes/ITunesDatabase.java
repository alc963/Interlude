package com.naugroup3.interlude.services.itunes;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.naugroup3.interlude.entities.itunes.ITunesArtist;
import com.naugroup3.interlude.entities.itunes.ITunesCollection;
import com.naugroup3.interlude.external.itunes.ITunesEntity;
import com.naugroup3.interlude.entities.itunes.ITunesLookup;
import com.naugroup3.interlude.entities.itunes.ITunesTrack;
import com.naugroup3.interlude.entities.itunes.ServiceIdToITunesTrack;
import com.naugroup3.interlude.repositories.itunes.ITunesArtistRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesCollectionRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesLookupRepository;
import com.naugroup3.interlude.repositories.itunes.ITunesTrackRepository;
import com.naugroup3.interlude.repositories.itunes.ServiceIdToITunesTrackRepo;
import com.naugroup3.interlude.repositories.itunes.ServiceIdToITunesTrackRepo.UnmatchedTrack;

@Service
public class ITunesDatabase {
    private ServiceIdToITunesTrackRepo service_id_to_itunes_track_repo;
    private ITunesTrackRepository track_repo;
    private ITunesCollectionRepository collection_repo;
    private ITunesArtistRepository artist_repo;
    private ITunesLookupRepository lookup_repo;

    public ITunesDatabase(ITunesTrackRepository track_repo, ITunesCollectionRepository collection_repo, ITunesArtistRepository artist_repo,
            ServiceIdToITunesTrackRepo service_id_to_itunes_track_repo, ITunesLookupRepository lookup_repo) {
        this.track_repo = track_repo;
        this.collection_repo = collection_repo;
        this.artist_repo = artist_repo;
        this.service_id_to_itunes_track_repo = service_id_to_itunes_track_repo;
        this.lookup_repo = lookup_repo;
    }

    public void saveArtist(ITunesArtist artist) {
        this.artist_repo.save(artist);
    }
    public void saveAlbum(ITunesCollection collection) {
        this.collection_repo.save(collection);
    }
    public void saveTrack(ITunesTrack track) { 
        this.track_repo.save(track);
    }
    public void saveServiceIdTrackIdMapping(ServiceIdToITunesTrack mapping) { 
        this.service_id_to_itunes_track_repo.save(mapping);
    }
    public void saveServiceIdTrackIdMapping(String service_id, Long track_id) { 
        this.saveServiceIdTrackIdMapping(new ServiceIdToITunesTrack(service_id, track_id));
    }

    public List<ITunesArtist> getArtistsIgnoreCase(String name) {
        return artist_repo.findByNameIgnoreCase(name);
    }

    public List<ITunesCollection> getArtistAlbums(Long artist_id) {
        return collection_repo.findByArtist_id(artist_id);
    }

    public List<ITunesTrack> getAlbumTracks(Long collection_id) {
        return track_repo.findByCollection_id(collection_id);
    }

    public Optional<ServiceIdToITunesTrack> serviceIdToItunesId(String service_id) {
        return service_id_to_itunes_track_repo.findById(service_id);
    }

    public List<UnmatchedTrack> unmatchedSpotifyTracks() {
        return service_id_to_itunes_track_repo.findUnmatchedSpotifyTracks();
    }

    public Optional<ITunesLookup> getLookup(ITunesEntity entity_type, String query) {
        return lookup_repo.findLookup(entity_type, query);
    }
    public void queueLookup(ITunesEntity entity_type, String query) {
        lookup_repo.insertIfAbsent(entity_type.name(), query);
    }
    public Optional<ITunesLookup> nextDueLookup() {
        return lookup_repo.findNextTrackDue();
    }
    public void saveLookup(ITunesLookup lookup) {
        lookup_repo.save(lookup);
    }
}
