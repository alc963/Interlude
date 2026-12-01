package com.naugroup3.interlude.entities.itunes;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.TimeZone;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.naugroup3.interlude.external.itunes.ITunesProxyTrack;
import com.naugroup3.interlude.repositories.itunes.ITunesTrackRepository;

import jakarta.persistence.EntityManager;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class ITunesTrackTimeZoneIntegrationTest {
    private static final Long TRACK_ID = 1L;

    @Container
    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void database_properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entity_manager;
    @Autowired private ITunesTrackRepository track_repo;

    private TimeZone original_time_zone;

    @BeforeEach
    void remember_time_zone() {
        original_time_zone = TimeZone.getDefault();
    }

    @AfterEach
    void restore_time_zone() {
        TimeZone.setDefault(original_time_zone);
    }

    // epoch seconds don't depend on the session's time zone, unlike a formatted timestamp
    private Instant stored(String column) {
        final Long millis = jdbc.queryForObject(
            "SELECT (EXTRACT(EPOCH FROM " + column + ") * 1000)::BIGINT FROM itunes_track WHERE id = ?", Long.class, TRACK_ID);
        return Instant.ofEpochMilli(millis);
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTC", "America/Phoenix", "Asia/Tokyo"})
    void stores_the_same_moment_in_every_jvm_time_zone(String time_zone) {
        TimeZone.setDefault(TimeZone.getTimeZone(time_zone));
        final Instant release_date = Instant.parse("2026-05-02T10:30:00Z");
        final ITunesProxyTrack proxy = new ITunesProxyTrack();
        proxy.setTrackId(TRACK_ID);
        proxy.setTrackName("Test Track");
        proxy.setTrackViewUrl("https://example.com/track");
        proxy.setReleaseDate("2026-05-02T12:30:00+02:00");

        final Instant before = Instant.now().minusSeconds(1);
        track_repo.saveAndFlush(new ITunesTrack(proxy));
        final Instant after = Instant.now().plusSeconds(1);
        entity_manager.clear();
        final ITunesTrack loaded = track_repo.findById(TRACK_ID).orElseThrow();

        assertThat(stored("release_date")).isEqualTo(release_date);
        assertThat(stored("created_at")).isBetween(before, after);
        assertThat(stored("modified_at")).isBetween(before, after);
        assertThat(loaded.getRelease_date()).isEqualTo(release_date);
        assertThat(loaded.getCreated_at()).isBetween(before, after);
        assertThat(loaded.getModified_at()).isBetween(before, after);
    }
}
