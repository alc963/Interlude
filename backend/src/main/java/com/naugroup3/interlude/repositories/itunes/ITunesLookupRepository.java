package com.naugroup3.interlude.repositories.itunes;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import com.naugroup3.interlude.external.itunes.ITunesEntity;
import com.naugroup3.interlude.entities.itunes.ITunesLookup;

public interface ITunesLookupRepository extends JpaRepository<ITunesLookup, UUID> {
    @Query("SELECT l FROM ITunesLookup l WHERE l.entity_type = ?1 AND l.query = ?2")
    Optional<ITunesLookup> find_lookup(ITunesEntity entity_type, String query);

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO itunes_lookups (entity_type, query) VALUES (CAST(?1 AS itunes_entity_type), ?2) ON CONFLICT DO NOTHING", nativeQuery = true)
    int insert_if_absent(String entity_type, String query);

    @Query(value = """
        SELECT * FROM itunes_lookups
        WHERE status = 'pending' AND (retry_after IS NULL OR retry_after <= now())
        ORDER BY CASE entity_type WHEN 'song' THEN 0 WHEN 'album' THEN 1 ELSE 2 END, attempted_at NULLS FIRST
        LIMIT 1
        """, nativeQuery = true)
    Optional<ITunesLookup> find_next_track_due();
}
