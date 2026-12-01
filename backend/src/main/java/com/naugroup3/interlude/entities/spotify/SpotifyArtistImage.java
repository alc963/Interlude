package com.naugroup3.interlude.entities.spotify;

import java.time.Instant;

import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "spotify_artist_image")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpotifyArtistImage {
    @Id
    private String artist_uri;
    @Column(length = 500)
    private String image_url;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant modified_at;

    public SpotifyArtistImage(String artist_uri, String image_url) {
        this.artist_uri = artist_uri;
        this.image_url = image_url;
    }
}
