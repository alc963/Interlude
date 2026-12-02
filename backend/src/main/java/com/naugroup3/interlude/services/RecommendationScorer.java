package com.naugroup3.interlude.services;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.naugroup3.interlude.repositories.itunes.AnalyzedTrack;

// scores how well a track fits the taste shown by a listener's seed tracks
final class RecommendationScorer {
    private static final double GENRE_WEIGHT = 0.5;
    private static final double MOOD_WEIGHT = 0.15;
    private static final double FEATURE_WEIGHT = 0.35;

    private final Map<String, Double> genre_share;
    private final Map<String, Double> mood_share;
    private final FeatureVector taste;

    // seeds must not be empty; a track that appears more than once counts more
    RecommendationScorer(List<AnalyzedTrack> seeds) {
        this.genre_share = shareOfEach(seeds.stream().map(seed -> seed.track().getPrimary_genre_name()).toList());
        this.mood_share = shareOfEach(seeds.stream().map(seed -> seed.mood().getMood()).toList());
        this.taste = FeatureVector.average(seeds.stream().map(seed -> FeatureVector.of(seed.mood())).toList());
    }

    double score(AnalyzedTrack candidate) {
        return GENRE_WEIGHT * genre_share.getOrDefault(candidate.track().getPrimary_genre_name(), 0.0)
            + MOOD_WEIGHT * mood_share.getOrDefault(candidate.mood().getMood(), 0.0)
            + FEATURE_WEIGHT * taste.similarityTo(FeatureVector.of(candidate.mood()));
    }

    private static Map<String, Double> shareOfEach(List<String> values) {
        final Map<String, Double> share = new HashMap<>();
        values.stream().filter(value -> value != null).forEach(value -> share.merge(value, 1.0 / values.size(), Double::sum));
        return share;
    }
}
