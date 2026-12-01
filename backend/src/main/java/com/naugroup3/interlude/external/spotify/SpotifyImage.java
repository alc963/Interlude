package com.naugroup3.interlude.external.spotify;

import java.util.Comparator;
import java.util.List;

public record SpotifyImage(String url, Integer height, Integer width) {
    private static final int PREFERRED_WIDTH = 300;

    public static String preferred_url(List<SpotifyImage> images) {
        if(images == null) return null;
        return images.stream()
            .filter(image -> image != null && image.url() != null)
            .min(Comparator.comparingInt(image -> image.width() == null ? Integer.MAX_VALUE : Math.abs(image.width() - PREFERRED_WIDTH)))
            .map(SpotifyImage::url).orElse(null);
    }
}
