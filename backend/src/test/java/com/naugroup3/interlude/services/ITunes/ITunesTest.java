package com.naugroup3.interlude.services.ITunes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ITunesTest {
    @Test
    void normalize_title_strips_itunes_suffixes_and_subtitles() {
        assertThat(ITunes.normalize_title("Monetize - Single")).isEqualTo("monetize");
        assertThat(ITunes.normalize_title("Extended Pleasure - EP")).isEqualTo("extended pleasure");
        assertThat(ITunes.normalize_title("Mastiff : Pink Tiles")).isEqualTo("mastiff");
        assertThat(ITunes.normalize_title("Dame Un Beso (feat. Mirabay Montoya) - Single")).isEqualTo("dame un beso");
        assertThat(ITunes.normalize_title("No seas así:/")).isEqualTo("no seas así");
        assertThat(ITunes.normalize_title(null)).isEmpty();
    }

    @Test
    void normalize_title_keeps_hyphenated_titles() {
        assertThat(ITunes.normalize_title("Spider-Man")).isEqualTo(ITunes.normalize_title("spider man"));
        assertThat(ITunes.normalize_title("Down To Earth")).isNotEqualTo(ITunes.normalize_title("Down"));
    }
}
