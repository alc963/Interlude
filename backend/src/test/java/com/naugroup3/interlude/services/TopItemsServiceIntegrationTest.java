package com.naugroup3.interlude.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.naugroup3.interlude.models.top.TopTrack;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository;
import com.naugroup3.interlude.repositories.spotify.SpotifyRecentlyPlayedRepository.TrackPlays;
import com.naugroup3.interlude.services.ITunes.ITunes;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TopItemsService.class)
@Testcontainers(disabledWithoutDocker = true)
class TopItemsServiceIntegrationTest {
    @Container
    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void database_properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private SpotifyRecentlyPlayedRepository recently_played_repository;
    @Autowired private TopItemsService top_items_service;
    @MockitoBean private ITunes itunes;

    private Long user_id;

    @BeforeEach
    void create_test_user() {
        user_id = jdbc.queryForObject(
            "INSERT INTO users (username, email, password_hash) VALUES (?, ?, ?) RETURNING id",
            Long.class,
            "integration-listener",
            "integration-listener@example.com",
            "not-used-by-this-test");
    }

    @AfterEach
    void remove_test_data() {
        jdbc.update("DELETE FROM spotify_recently_played WHERE user_id = ?", user_id);
        jdbc.update("DELETE FROM users WHERE id = ?", user_id);
    }

    private void save_play(String uri, String name, Instant played_at) {
        jdbc.update("""
            INSERT INTO spotify_recently_played
                (user_id, track_uri, track_name, artist_name, album_name, played_at, created_at)
            VALUES (?, ?, ?, ?, ?, ?, now())
            """,
            user_id,
            uri,
            name,
            "Test Artist",
            "Test Album",
            Timestamp.from(played_at));
    }

    @Test
    void combines_saved_listens_with_top_items_service() {
        Instant now = Instant.now();
        save_play("spotify:track:repeat", "Heavy Rotation", now.minusSeconds(1));
        save_play("spotify:track:repeat", "Heavy Rotation", now.minusSeconds(2));
        save_play("spotify:track:repeat", "Heavy Rotation", now.minusSeconds(3));
        save_play("spotify:track:once", "One-Time Song", now.minusSeconds(4));

        List<TrackPlays> stored_plays = recently_played_repository.find_top_tracks(user_id, PageRequest.of(0, 10));
        List<TopTrack> top_tracks = top_items_service.top_tracks(user_id, 10);

        assertThat(stored_plays).extracting(TrackPlays::getTrackName)
            .containsExactly("Heavy Rotation", "One-Time Song");
        assertThat(top_tracks).extracting(TopTrack::name)
            .containsExactly("Heavy Rotation", "One-Time Song");
        assertThat(top_tracks).extracting(TopTrack::playCount)
            .containsExactly(3L, 1L);
    }
}
