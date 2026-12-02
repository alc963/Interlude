package com.naugroup3.interlude.repositories.itunes;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.naugroup3.interlude.entities.itunes.ITunesTrack;

public interface ITunesTrackRepository extends JpaRepository<ITunesTrack, Long> {
    List<ITunesTrack> findByCollection_id(Long collection_id);

    @Query("SELECT t FROM ITunesTrack t WHERE t.preview_url IS NOT NULL AND NOT EXISTS (SELECT 1 FROM ITunesTrackSampleMood m WHERE m.id = t.id)")
    List<ITunesTrack> findUnprocessedTracks();

    @Query("SELECT new com.naugroup3.interlude.repositories.itunes.AnalyzedTrack(t, m) FROM ITunesTrack t JOIN ITunesTrackSampleMood m ON m.id = t.id WHERE t.id IN ?1")
    List<AnalyzedTrack> findAnalyzedTracks(Collection<Long> track_ids);

    @Query("SELECT new com.naugroup3.interlude.repositories.itunes.AnalyzedTrack(t, m) FROM ITunesTrack t JOIN ITunesTrackSampleMood m ON m.id = t.id WHERE t.id NOT IN ?1")
    List<AnalyzedTrack> findAnalyzedTracksExcluding(Collection<Long> track_ids);
}
