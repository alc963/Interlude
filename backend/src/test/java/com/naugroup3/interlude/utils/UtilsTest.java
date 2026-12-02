package com.naugroup3.interlude.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.format.DateTimeParseException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UtilsTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void returns_null_for_missing_release_date(String release_date) {
        assertThat(Utils.parseReleaseDate(release_date)).isNull();
    }

    @Test
    void parses_utc_release_date() {
        assertThat(Utils.parseReleaseDate("2026-05-02T12:30:00Z"))
            .isEqualTo(Instant.parse("2026-05-02T12:30:00Z"));
    }

    @Test
    void converts_offset_release_date_to_utc() {
        assertThat(Utils.parseReleaseDate("2026-05-02T12:30:00+02:00"))
            .isEqualTo(Instant.parse("2026-05-02T10:30:00Z"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-date", "2024-05-01", "2024-05-01T12:30:00"})
    void throws_for_unparseable_release_date(String release_date) {
        assertThatThrownBy(() -> Utils.parseReleaseDate(release_date))
            .isInstanceOf(DateTimeParseException.class);
    }
}
