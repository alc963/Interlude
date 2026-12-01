package com.naugroup3.interlude.services.musicanalyzer.mooddetector;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class MoodClassifier {
    private static final String[] NOTES = { "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B" };

    private static final double MAX_BRIGHTNESS_CENTROID = 5000.0;

    private record Reference(String mood, double energy, double tempo, double brightness) {}

    private static final List<Reference> REFERENCES = List.of(
        new Reference("House", 0.15, 125, 0.6),
        new Reference("Techno", 0.16, 130, 0.4),
        new Reference("Disco", 0.14, 115, 0.7),
        new Reference("Ambient", 0.04, 70, 0.5),
        new Reference("DnB", 0.18, 170, 0.5),
        new Reference("Downtempo", 0.08, 90, 0.4));

    private MoodClassifier() {}

    static MoodDetector.MoodResult classify(Features.Extracted f) {
        final double tempo = correctHalfTempo(f.tempo(), f.energy());
        final double brightness = Math.min(f.spectralCentroid() / MAX_BRIGHTNESS_CENTROID, 1.0);
        final String key = determineKey(f.chroma());
        final MoodRules.Sound sound = new MoodRules.Sound(tempo, f.energy(), brightness, determineMajorMinor(f.chroma()));
        return new MoodDetector.MoodResult(
            MoodRules.label(sound, f.tempoConfidence(), f.zeroCrossingRate()),
            f.energy(),
            brightness,
            tempo,
            key,
            calculateSimilarityScores(f.energy(), tempo, brightness),
            generateExplanation(f.energy(), tempo, brightness, key));
    }

    // very loud tracks in this range are assumed to have been detected at half their real tempo
    private static double correctHalfTempo(double tempo, double energy) {
        return 80 <= tempo && tempo <= 145 && energy > 0.8 ? tempo * 2.0 : tempo;
    }

    private static boolean determineMajorMinor(double[] chroma) {
        final int root = argmax(chroma);
        return chroma[(root + 4) % 12] > chroma[(root + 3) % 12];
    }

    private static String determineKey(double[] chroma) {
        return NOTES[argmax(chroma)] + (determineMajorMinor(chroma) ? " major" : " minor");
    }

    private static int argmax(double[] x) {
        int best = 0;
        for (int i = 1; i < x.length; i++) if (x[i] > x[best]) best = i;
        return best;
    }

    private static Map<String, Double> calculateSimilarityScores(double energy, double tempo, double brightness) {
        final Map<String, Double> similarities = new LinkedHashMap<>();
        for (Reference ref : REFERENCES) {
            final double energy_diff = Math.abs(energy - ref.energy());
            final double tempo_diff = Math.abs(tempo - ref.tempo()) / 100;
            final double brightness_diff = Math.abs(brightness - ref.brightness());

            final double distance = Math.sqrt(Math.pow(energy_diff * 2, 2) + Math.pow(tempo_diff * 3, 2) + Math.pow(brightness_diff, 2));
            final double similarity = Math.max(0.0, 1.0 - distance / 3.0);
            similarities.put(ref.mood(), Math.rint(similarity * 100) / 100);
        }
        return similarities;
    }

    private static String generateExplanation(double energy, double tempo, double brightness, String key) {
        final String energy_desc;
        if (energy < 0.1) energy_desc = "Very low";
        else if (energy < 0.2) energy_desc = "Low";
        else if (energy < 0.35) energy_desc = "Moderate";
        else if (energy < 0.5) energy_desc = "High";
        else energy_desc = "Very high";

        final String bright_desc;
        if (brightness < 0.3) bright_desc = "dark/mellow";
        else if (brightness < 0.6) bright_desc = "balanced";
        else bright_desc = "bright/sharp";

        final String tempo_desc;
        if (tempo < 80) tempo_desc = "slow";
        else if (tempo < 110) tempo_desc = "moderate";
        else if (tempo < 130) tempo_desc = "dance";
        else if (tempo < 150) tempo_desc = "fast";
        else tempo_desc = "very fast";

        return String.format(Locale.ROOT, "%s energy (%.3f), %s tempo (%.1f BPM), %s timbre, key of %s",
            energy_desc, energy, tempo_desc, tempo, bright_desc, key);
    }
}
