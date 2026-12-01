package com.naugroup3.interlude.services.itunes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ITunesTest {
    @Test
    void normalize_title_strips_itunes_suffixes_and_subtitles() {
        assertThat(ITunes.normalizeTitle("Monetize - Single")).isEqualTo("monetize");
        assertThat(ITunes.normalizeTitle("Extended Pleasure - EP")).isEqualTo("extended pleasure");
        assertThat(ITunes.normalizeTitle("Mastiff : Pink Tiles")).isEqualTo("mastiff");
        assertThat(ITunes.normalizeTitle("Dame Un Beso (feat. Mirabay Montoya) - Single")).isEqualTo("dame un beso");
        assertThat(ITunes.normalizeTitle("No seas así:/")).isEqualTo("no seas así");
        assertThat(ITunes.normalizeTitle(null)).isEmpty();
    }

    @Test
    void normalize_title_keeps_hyphenated_titles() {
        assertThat(ITunes.normalizeTitle("Spider-Man")).isEqualTo(ITunes.normalizeTitle("spider man"));
        assertThat(ITunes.normalizeTitle("Down To Earth")).isNotEqualTo(ITunes.normalizeTitle("Down"));
    }
}
