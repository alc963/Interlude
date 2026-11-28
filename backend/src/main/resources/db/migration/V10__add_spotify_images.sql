ALTER TABLE spotify_recently_played ADD COLUMN album_image_url VARCHAR(500);
ALTER TABLE spotify_currently_playing ADD COLUMN album_image_url VARCHAR(500);

CREATE TABLE spotify_artist_image (
	artist_uri VARCHAR(255) PRIMARY KEY,
	image_url VARCHAR(500),
	modified_at TIMESTAMP WITH TIME ZONE NOT NULL
);
