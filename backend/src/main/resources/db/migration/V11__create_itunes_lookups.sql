CREATE TYPE itunes_entity_type AS ENUM ('musicArtist', 'album', 'song');
CREATE TYPE itunes_lookup_status AS ENUM ('pending', 'success', 'failed');

CREATE TABLE itunes_lookups (
	id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
	entity_type itunes_entity_type NOT NULL,
	query VARCHAR(255) NOT NULL,
	status itunes_lookup_status NOT NULL DEFAULT 'pending',
	attempts INTEGER NOT NULL DEFAULT 0,
	attempted_at TIMESTAMP WITH TIME ZONE,
	retry_after TIMESTAMP WITH TIME ZONE,
	CONSTRAINT uq_itunes_lookups_entity_type_query UNIQUE (entity_type, query)
);

CREATE INDEX idx_itunes_lookups_status_retry_after ON itunes_lookups (status, retry_after);
