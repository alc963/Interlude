package com.naugroup3.interlude.entities.itunes;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.naugroup3.interlude.external.itunes.ITunesEntity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "itunes_lookups")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ITunesLookup {
    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private ITunesEntity entity_type;
    @Column(nullable = false)
    private String query;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private ITunesLookupStatus status;
    @Column(nullable = false)
    private int attempts;
    private Instant attempted_at;
    private Instant retry_after;

    public void succeed(Instant now) {
        this.attempts++;
        this.attempted_at = now;
        this.retry_after = null;
        this.status = ITunesLookupStatus.success;
    }

    public void retry_later(Instant now, Instant retry_after, int max_attempts) {
        this.attempts++;
        this.attempted_at = now;
        this.retry_after = retry_after;
        if(this.attempts >= max_attempts) this.status = ITunesLookupStatus.failed;
    }
}
