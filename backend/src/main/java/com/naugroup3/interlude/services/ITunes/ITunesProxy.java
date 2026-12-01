package com.naugroup3.interlude.services.ITunes;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.dao.DataAccessException;

import com.fasterxml.jackson.core.type.TypeReference;

import com.naugroup3.interlude.entities.itunes.ITunesArtist;
import com.naugroup3.interlude.entities.itunes.ITunesCollection;
import com.naugroup3.interlude.external.itunes.ITunesEntity;
import com.naugroup3.interlude.external.itunes.ITunesProxyArtist;
import com.naugroup3.interlude.external.itunes.ITunesProxyCollection;
import com.naugroup3.interlude.external.itunes.ITunesProxyTrack;
import com.naugroup3.interlude.external.itunes.ITunesResponse;
import com.naugroup3.interlude.external.itunes.ITunesResultBase;
import com.naugroup3.interlude.entities.itunes.ITunesTrack;
import com.naugroup3.interlude.utils.Expected;
import com.naugroup3.interlude.utils.Fetch;

import lombok.extern.slf4j.Slf4j;

// calls are synchronous and unthrottled, ITunes paces them through the itunes_lookups queue
@Slf4j
public class ITunesProxy {
    private static final String BASE_URL = "https://itunes.apple.com";
    private static final int SEARCH_LIMIT = 20;
    private static final int LOOKUP_LIMIT = 200;

    private final ITunesDatabase database;

    public ITunesProxy(ITunesDatabase database) {
        this.database = database;
    }

    private <Type> Expected<Type, HttpResponse<String>> get_api(String path, Map<String, Object> params, TypeReference<Type> type) {
        final String href = String.format("%s/%s", BASE_URL, path);
        final var request = HttpRequest.newBuilder().GET();
        try {
            return Fetch.request_json(href, params, request, type);
        } catch (RuntimeException e) {
            return new Expected.Failure<>(null);
        }
    }

    private <Result extends ITunesResultBase> Expected<List<Result>, HttpResponse<String>> search_api(Class<Result> type, String term, ITunesEntity entity, Integer limit) {
        assert limit > 0 && limit <= 200 : "Limit must be within [1-200]";
        final Map<String, Object> params = new HashMap<>();
        params.put("term", term);
        params.put("media", "music");
        params.put("limit", limit);
        params.put("entity", entity.name());
        final var response = get_api("search", params, new TypeReference<ITunesResponse<ITunesResultBase>>(){});
        if (response.has_value()) return new Expected.Success<>(response.value().items(type));
        return new Expected.Failure<>(response.error());
    }

    private <Result extends ITunesResultBase> Expected<List<Result>, HttpResponse<String>> lookup_api(Class<Result> type, Long id, ITunesEntity entity, Integer limit) {
        assert limit > 0 && limit <= 200 : "Limit must be within [1-200]";
        final Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("limit", limit);
        params.put("entity", entity.name());
        final var response = get_api("lookup", params, new TypeReference<ITunesResponse<ITunesResultBase>>(){});
        if (response.has_value()) return new Expected.Success<>(response.value().items(type));
        return new Expected.Failure<>(response.error());
    }

    private <ProxyType, DatabaseType> Expected<List<DatabaseType>, HttpResponse<String>> to_database_model(Expected<List<ProxyType>, HttpResponse<String>> result, Function<ProxyType, DatabaseType> convert_fn, Consumer<DatabaseType> insert_database_fn) {
        if (!result.has_value()) return new Expected.Failure<>(result.error());
        final List<DatabaseType> saved = new ArrayList<>();
        for (ProxyType item : result.value()) {
            final DatabaseType model = convert_fn.apply(item);
            try {
                insert_database_fn.accept(model);
                saved.add(model);
            } catch (DataAccessException e) {
                log.warn("Skipping iTunes res; could not be saved: {}", e.getMostSpecificCause().getMessage());
            }
        }
        return new Expected.Success<>(saved);
    }

    public Expected<List<ITunesArtist>, HttpResponse<String>> search_artists(String artist) {
        return to_database_model(search_api(ITunesProxyArtist.class, artist, ITunesEntity.musicArtist, SEARCH_LIMIT), ITunesArtist::new, database::save_artist);
    }
    public Expected<List<ITunesCollection>, HttpResponse<String>> artist_albums(Long artist_id) {
        return to_database_model(lookup_api(ITunesProxyCollection.class, artist_id, ITunesEntity.album, LOOKUP_LIMIT), ITunesCollection::new, database::save_album);
    }
    public Expected<List<ITunesTrack>, HttpResponse<String>> album_tracks(Long collection_id) {
        return to_database_model(lookup_api(ITunesProxyTrack.class, collection_id, ITunesEntity.song, LOOKUP_LIMIT), ITunesTrack::new, database::save_track);
    }
}
