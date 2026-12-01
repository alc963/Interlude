package com.naugroup3.interlude.services.musicanalyzer.mooddetector;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoodRulesTest {
    private static String label(double tempo, double energy, double brightness, boolean is_major, double tempo_confidence, double zero_crossing_rate) {
        return MoodRules.label(new MoodRules.Sound(tempo, energy, brightness, is_major), tempo_confidence, zero_crossing_rate);
    }

    @ParameterizedTest
    @CsvSource({
        "0.14, 0.5, Ambient/Drone",
        "0.15, 0.5, Atmospheric/Textural",
        "0.49, 0.5, Atmospheric/Textural",
        "0.50, 0.2, Atmospheric/Textural",
        "0.50, 0.3, Noise/Experimental",
        "0.70, 0.2, Harsh Noise/Experimental",
    })
    void weak_beats_are_labelled_by_energy(double energy, double brightness, String mood) {
        assertThat(label(120, energy, brightness, true, 0.19, 0.5)).isEqualTo(mood);
    }

    @ParameterizedTest
    @CsvSource({ "0.30, Glitch/Experimental", "0.31, Harsh Noise/Experimental" })
    void noisy_tracks_are_labelled_by_energy(double energy, String mood) {
        assertThat(label(120, energy, 0.5, true, 0.2, 0.26)).isEqualTo(mood);
    }

    @ParameterizedTest
    @CsvSource({
        // techno
        "120, 0.50, 0.39, true,  Techno/Dark",
        "145, 0.50, 0.40, true,  Techno/Industrial",
        // club
        "115, 0.71, 0.51, true,  Techno/Industrial",
        "115, 0.71, 0.50, true,  Techno/Dark",
        "114, 0.71, 0.50, true,  Energetic/Rave",
        "100, 0.15, 0.90, true,  Disco/Funk",
        "115, 0.49, 0.90, true,  Disco/Funk",
        "115, 0.50, 0.51, true,  House/Dance",
        "115, 0.50, 0.51, false, Dark House",
        "116, 0.49, 0.41, true,  Disco/Funk",
        "116, 0.49, 0.40, true,  Club/Groovy",
        // drum & bass
        "148, 0.41, 0.50, true,  Drum & Bass",
        "180, 0.40, 0.50, true,  Breakbeat/Fast",
        "180, 0.25, 0.50, true,  Fast/Atmospheric",
        // very fast or very loud
        "90,  0.81, 0.50, true,  Hard/Aggressive",
        "90,  0.80, 0.50, true,  Energetic/Rave",
        "181, 0.61, 0.50, true,  Energetic/Rave",
        "181, 0.60, 0.50, true,  Driving Electronic",
        // quiet
        "69,  0.09, 0.50, true,  Ambient/Atmospheric",
        "69,  0.10, 0.50, false, Melancholic/Sad",
        "69,  0.10, 0.50, true,  Downtempo/Relaxed",
        "70,  0.09, 0.39, true,  Downtempo/Dark",
        "70,  0.09, 0.40, true,  Ambient/Chill",
        "99,  0.12, 0.40, true,  Midtempo Groove",
        "100, 0.14, 0.40, true,  Minimal/Sparse",
        // everything else
        "131, 0.25, 0.50, true,  Upbeat/Moderate",
        "99,  0.25, 0.50, true,  Moderate Groove",
        "99,  0.20, 0.50, true,  Relaxed/Moderate",
    })
    void rhythmic_tracks_are_labelled_by_the_first_matching_rule(double tempo, double energy, double brightness, boolean is_major, String mood) {
        assertThat(label(tempo, energy, brightness, is_major, 0.2, 0.25)).isEqualTo(mood);
    }
}
