package com.naugroup3.interlude.services.musicanalyzer.mooddetector;

import java.util.List;

/*
 * The mood of a track is the label of the first rule it matches, so order matters: a rule only sees
 * tracks that every rule above it rejected. Each table ends with a rule that matches anything.
 */
final class MoodRules {
    record Sound(double tempo, double energy, double brightness, boolean isMajor) {}

    private enum Mode { EITHER, MAJOR, MINOR }

    @FunctionalInterface
    private interface Range {
        boolean contains(double value);
    }

    private record Rule(String label, Range tempo, Range energy, Range brightness, Mode mode) {
        boolean matches(Sound sound) {
            return tempo.contains(sound.tempo())
                && energy.contains(sound.energy())
                && brightness.contains(sound.brightness())
                && (mode == Mode.EITHER || (mode == Mode.MAJOR) == sound.isMajor());
        }
    }

    private static final double WEAK_BEAT_CONFIDENCE = 0.2;
    private static final double NOISY_ZERO_CROSSING_RATE = 0.25;

    private static final Range ANY = value -> true;

    // the beat is too weak for the tempo to mean anything
    private static final List<Rule> WEAK_BEAT = List.of(
        rule("Ambient/Drone",            ANY, below(0.15)),
        rule("Atmospheric/Textural",     ANY, below(0.50)),
        rule("Atmospheric/Textural",     ANY, below(0.70), below(0.3)),
        rule("Noise/Experimental",       ANY, below(0.70)),
        rule("Harsh Noise/Experimental", ANY, ANY));

    private static final List<Rule> NOISY = List.of(
        rule("Harsh Noise/Experimental", ANY, above(0.3)),
        rule("Glitch/Experimental",      ANY, ANY));

    private static final List<Rule> RHYTHMIC = List.of(
        // techno
        rule("Techno/Dark",              between(120, 145), atLeast(0.50), below(0.4)),
        rule("Techno/Industrial",        between(120, 145), atLeast(0.50)),

        // club
        rule("Techno/Industrial",        between(115, 130), above(0.7), above(0.5)),
        rule("Techno/Dark",              between(115, 130), above(0.7)),
        rule("Energetic/Rave",           between(100, 130), above(0.7)),
        rule("Disco/Funk",               between(100, 115), fromUpTo(0.15, 0.5)),
        rule("House/Dance",              between(100, 130), atLeast(0.15), above(0.5), Mode.MAJOR),
        rule("Dark House",               between(100, 130), atLeast(0.15), above(0.5), Mode.MINOR),
        rule("Disco/Funk",               between(100, 130), atLeast(0.15), above(0.4)),
        rule("Club/Groovy",              between(100, 130), atLeast(0.15)),

        // drum & bass
        rule("Drum & Bass",              between(148, 180), above(0.4)),
        rule("Breakbeat/Fast",           between(148, 180), above(0.25)),
        rule("Fast/Atmospheric",         between(148, 180), ANY),

        // very fast or very loud
        rule("Hard/Aggressive",          ANY,        above(0.8)),
        rule("Energetic/Rave",           ANY,        above(0.7)),
        rule("Energetic/Rave",           above(180), above(0.6)),
        rule("Driving Electronic",       above(180), ANY),

        // quiet
        rule("Ambient/Atmospheric",      below(70),  below(0.1)),
        rule("Melancholic/Sad",          below(70),  below(0.2), ANY, Mode.MINOR),
        rule("Downtempo/Relaxed",        below(70),  below(0.2)),
        rule("Downtempo/Dark",           below(100), below(0.1), below(0.4)),
        rule("Ambient/Chill",            below(100), below(0.12)),
        rule("Midtempo Groove",          below(100), below(0.2)),
        rule("Minimal/Sparse",           ANY,        below(0.2)),

        // everything else
        rule("Upbeat/Moderate",          above(100), atLeast(0.25)),
        rule("Moderate Groove",          ANY,        atLeast(0.25)),
        rule("Relaxed/Moderate",         ANY,        ANY));

    private MoodRules() {}

    static String label(Sound sound, double tempo_confidence, double zero_crossing_rate) {
        return rulesFor(tempo_confidence, zero_crossing_rate).stream()
            .filter(rule -> rule.matches(sound))
            .findFirst()
            .orElseThrow()
            .label();
    }

    private static List<Rule> rulesFor(double tempo_confidence, double zero_crossing_rate) {
        if (tempo_confidence < WEAK_BEAT_CONFIDENCE) return WEAK_BEAT;
        if (zero_crossing_rate > NOISY_ZERO_CROSSING_RATE) return NOISY;
        return RHYTHMIC;
    }

    private static Rule rule(String label, Range tempo, Range energy) {
        return rule(label, tempo, energy, ANY);
    }
    private static Rule rule(String label, Range tempo, Range energy, Range brightness) {
        return rule(label, tempo, energy, brightness, Mode.EITHER);
    }
    private static Rule rule(String label, Range tempo, Range energy, Range brightness, Mode mode) {
        return new Rule(label, tempo, energy, brightness, mode);
    }

    private static Range below(double limit) {
        return value -> value < limit;
    }
    private static Range above(double limit) {
        return value -> value > limit;
    }
    private static Range atLeast(double limit) {
        return value -> value >= limit;
    }
    // includes min but not max
    private static Range fromUpTo(double min, double max) {
        return value -> min <= value && value < max;
    }
    // includes both ends
    private static Range between(double min, double max) {
        return value -> min <= value && value <= max;
    }
}
