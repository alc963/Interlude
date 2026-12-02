package com.naugroup3.interlude.services;

import java.util.List;
import java.util.function.ToDoubleFunction;

import com.naugroup3.interlude.entities.itunes.ITunesTrackSampleMood;

// the audio features tracks are compared by, each scaled to [0, 1]
record FeatureVector(double valence, double arousal, double danceability, double acousticness,
        double instrumentalness, double energy, double brightness, double tempo) {
    private static final double MAX_TEMPO = 300.0;

    private static final List<ToDoubleFunction<FeatureVector>> DIMENSIONS = List.of(
        FeatureVector::valence, FeatureVector::arousal, FeatureVector::danceability, FeatureVector::acousticness,
        FeatureVector::instrumentalness, FeatureVector::energy, FeatureVector::brightness, FeatureVector::tempo);

    static FeatureVector of(ITunesTrackSampleMood mood) {
        return new FeatureVector(
            mood.getValence(),
            mood.getArousal(),
            mood.getDanceability(),
            mood.getAcousticness(),
            mood.getInstrumentalness(),
            clamp01(mood.getEnergy()),
            clamp01(mood.getBrightness()),
            clamp01(mood.getTempo() / MAX_TEMPO));
    }

    static FeatureVector average(List<FeatureVector> vectors) {
        return new FeatureVector(
            mean(vectors, FeatureVector::valence),
            mean(vectors, FeatureVector::arousal),
            mean(vectors, FeatureVector::danceability),
            mean(vectors, FeatureVector::acousticness),
            mean(vectors, FeatureVector::instrumentalness),
            mean(vectors, FeatureVector::energy),
            mean(vectors, FeatureVector::brightness),
            mean(vectors, FeatureVector::tempo));
    }

    // 1 = identical; 0 = different
    double similarityTo(FeatureVector other) {
        double distance_squared = 0;
        for(ToDoubleFunction<FeatureVector> dimension : DIMENSIONS) {
            final double difference = dimension.applyAsDouble(this) - dimension.applyAsDouble(other);
            distance_squared += difference * difference;
        }
        return 1.0 - Math.sqrt(distance_squared / DIMENSIONS.size());
    }

    private static double mean(List<FeatureVector> vectors, ToDoubleFunction<FeatureVector> dimension) {
        double sum = 0;
        for(FeatureVector vector : vectors) sum += dimension.applyAsDouble(vector);
        return sum / vectors.size();
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
