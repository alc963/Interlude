# Interlude — Maintainability Report

Nov 30, 2026 · @Jeff

## Summary

Interlude is moderately maintainable today, but four structural habits will make each new feature more expensive than the last. The backend has the right layers (`controllers`, `services`, `repositories`, `models`), but the boundaries leak, and the background pipeline only makes sense once you have traced it by hand.

The five issues that cost the most:

1. **Business logic in controllers, HTTP concerns in services.** `FriendsController` holds the whole friendship state machine. `CurrentUserService` throws `ResponseStatusException`.
2. **A god class at the centre of the pipeline.** `services/ITunes/ITunes.java` mixes event handling, two schedulers, a retry policy, a matching algorithm and string normalisation. It is wired through events and `new ITunesProxy(...)` rather than injection.
3. **Copy-paste duplication on both tiers.** `MeController` and `UsersController` expose the same six endpoints. Limit validation appears three ways. `GenreWidget`/`MoodWidget` and the `table/*Widget` files are near-clones.
4. **No naming convention.** Java uses snake\_case for 83 public methods and camelCase for 29. Package names come in three casings (`Spotify`, `spotify`, `mood_detector`). JSON fields mix `artworkUrl` and `artwork_url`.
5. **Dead code.** `RateLimiter` and `SharedRateLimitBudget` (with a locking bug), `AlbumsWidget`, `mock_data.ts`, `User.spotify_token`, four unused `ITunesDatabase` methods and `ServiceIdToITunesTrackRepo.find_artwork` all have to be read and maintained, yet nothing in production calls them.

**Scope.** I read every controller, every service, `utils/`, `InterludeApplication`, the security configuration, about a third of `models/` and `repositories/`, and roughly two thirds of `frontend/src` (all of `bridge/`, `hooks/`, `routes.tsx`, `layout.tsx`, and representative pages and widgets). I ignored commented-out code and generated or binary assets.

## Codebase overview

Interlude is a Spring Boot API (about 4,900 lines of Java across 103 files) with a React + TypeScript frontend (about 2,400 lines across 38 files). The two talk over a hand-written bridge, `frontend/src/bridge/api_bridge.ts`.

| Area | Folders | What lives there |
| --- | --- | --- |
| HTTP layer | `controllers/`, `controllers/spotify/` | 7 REST controllers: auth, me, users, friends, recommendations, Spotify OAuth and API |
| Domain and integration | `services/`, `services/Spotify/`, `services/ITunes/`, `services/MusicAnalyzer/` | Stats, recommendations, Spotify polling, iTunes matching, audio mood analysis (ffmpeg + ONNX) |
| Persistence | `repositories/`, `repositories/spotify/`, `repositories/itunes/`, `resources/db/migration/` | Spring Data repositories, many with hand-written JPQL or native SQL; 11 Flyway migrations |
| Data classes | `models/`, `models/spotify/`, `models/itunes/`, `models/top/` | Entities, API DTOs, response DTOs and events, all mixed together (see A2) |
| Cross-cutting | `utils/`, `utils/jwt/`, `exceptions/` | JWT security, an HTTP helper, validation, an unused rate limiter |
| Frontend | `pages/`, `components/`, `hooks/`, `bridge/` | 8 pages, table and pie widgets, data hooks, API client and types |

Most of the backend's work happens in the background, not in request handlers. The drawing shows how a listened track ends up with a mood. The highlighted client is where a read becomes a write; the warning box is the startup work that runs twice (A4, A5).

&#91;embedded content: backend background pipeline · 5 stages, 4 triggers\]

No single class owns this flow. It emerges from 3 schedulers, 1 event, 1 worker thread and 2 startup hooks spread across 5 classes.

## Architecture issues

The biggest structural risk is that subsystems share database tables and static helpers instead of talking through interfaces. A change in one place breaks code in a folder you would not think to check.

### A1. The package layout follows layers, not features, and is named three ways

To change one feature, such as friends, you edit `controllers/FriendsController.java`, `models/Friendship.java` and `repositories/FriendshipRepository.java`, plus `bridge/types/friends.ts`, `hooks/useFriends.ts` and `pages/Friends.tsx` on the frontend. Package casing is inconsistent:

- `services/Spotify`, `services/ITunes` and `services/MusicAnalyzer` are PascalCase, which breaks the Java convention.
- `services/MusicAnalyzer/mood_detector` is snake\_case.
- `controllers/spotify`, `models/itunes` and `repositories/spotify` are lowercase.

The same concept gets a different package name in each layer (`ITunes` vs `itunes`). Developers have to remember which spelling applies where. A feature-first layout (`auth/`, `friends/`, `spotify/`, `itunes/`, `analysis/`, `stats/`), each holding its own controller, service, repository and entities, would keep each change in one folder.

### A2. `models/` mixes five different kinds of class

- JPA entities: `User`, `Friendship`, `SpotifyRecentlyPlayed`, `ITunesTrack`
- External-API DTOs: `SpotifyTrack`, `SpotifyAlbum`, `ITunesProxyTrack`, `ITunesResponse`
- Outbound response DTOs: `top/TopTrack`, `RecommendedTrack`
- An application event: `spotify/SpotifyTracksFetchedEvent`
- A Jackson deserializer: `itunes/ITunesResultDeserializer`

Meanwhile, other response DTOs are nested records inside controllers (`FriendsController.FriendResponse`, `MeController.MeResponse`, `UsersController.UserResponse`). So there are two conventions for where a DTO lives, and the folder name says nothing about a class's role.

### A3. Persistence entities depend on third-party API shapes

Entity constructors take external DTOs directly:

```java
public ITunesTrack(ITunesProxyTrack track) { ... this.release_date = Utils.parse_release_date(track.getReleaseDate()); ... }
public SpotifyRecentlyPlayed(Long user_id, SpotifyTrack track, Instant played_at) { ... SpotifyImage.preferred_url(track.album().images()) ... }
public SpotifySession(Long user_id, SpotifyTokenResponse tokens) { apply_tokens(tokens); }
public ITunesTrackSampleMood(Long track_id, MoodResult mood, MusicAnalytics analytics) { ... }
```

If a field changes in the Spotify or iTunes payload, or in the analyser output, the database entity must be edited too. Mapping belongs in the integration layer, for example a `SpotifyMapper` next to `SpotifyApiClient`, so entities depend on nothing external.

### A4. The background pipeline is implicit and triggered by side effects

Analysing a track runs through three `@Scheduled` methods, an application event, a private executor, an `ApplicationReadyEvent` listener and a `CommandLineRunner`. No single class describes the flow; the drawing in *Codebase overview* reconstructs it. Most surprising, `SpotifyApiClient.getCurrentlyPlaying` publishes `SpotifyTracksFetchedEvent` as a side effect of a read. So a plain `GET /spotify/currently-playing` writes to the iTunes tables. The frontend calls that endpoint as a connection probe in `useSpotifyStatus` on every change to `location.search`. An HTTP client should return data; publishing domain events belongs in `SpotifyListeningHistoryService`.

### A5. Startup work is duplicated, and the application class is also a controller

`InterludeApplication.run()` calls `itunes.enqueue_all_unprocessed_tracks()`. Separately, `MusicAnalyzer.enqueue_unprocessed()` runs on `ApplicationReadyEvent`. Both call `find_unprocessed_tracks()` and enqueue every row; only the in-memory `pending` set prevents double analysis. `InterludeApplication` is also a `@RestController` serving `/` and `/health`. The runner thread writes its `is_ready` field, which is not `volatile`. It also mixes tab and space indentation and uses the C-style `String args[]`.

### A6. Subsystems are coupled through each other's tables

- `repositories/spotify/SpotifyRecentlyPlayedRepository.find_top_genres` and `find_top_moods` join `ServiceIdToITunesTrack`, `ITunesTrack` and `ITunesTrackSampleMood`.
- `repositories/itunes/ServiceIdToITunesTrackRepo.find_unmatched_spotify_tracks` reads `spotify_recently_played` and `spotify_currently_playing` in native SQL.
- `RecommendationService` reads Spotify history, iTunes tracks and moods directly, and calls the static `ITunes.normalize_title`.

Renaming an iTunes column therefore breaks a Spotify repository. Cross-subsystem queries should live in one read-model service (for example `ListeningStatsQueries`) that both sides can see.

### A7. Two HTTP stacks, plus hand-wired and static dependencies

Spotify calls use Spring's `RestClient`. iTunes calls and sample downloads use the static `utils/Fetch` (`java.net.http`). `Fetch` hard-codes an `ObjectMapper` registered with `ITunesResultDeserializer`, so a generic utility depends on the iTunes domain. Several dependencies cannot be swapped:

- `ITunes` builds its collaborator directly: `this.proxy = new ITunesProxy(database);`.
- `MusicAnalyzer` defaults to the static `MoodDetector::analyze` and `Vibesnet::analyze`.
- `Vibesnet` keeps `private static OrtSession session` as global mutable state.

These can only be replaced through package-private test constructors.

### A8. Environment details are hard-coded in several places

- `frontend/src/bridge/api_bridge.ts`: `window.location.hostname === "interlude.sumii.me" ? "https://iapi.sumii.me" : "http://127.0.0.1:8082"`
- `SecurityConfiguration.cors_configuration_source`: `List.of("http://127.0.0.1:8081", "http://localhost:8081", "https://interlude.sumii.me")`
- `application.yml`: `frontend-url: ${FRONTEND_URL:https://interlude.sumii.me}`
- In-class URL constants: `SpotifyApiClient.API_URL`, `ITunesProxy.BASE_URL`, and the inline `"https://accounts.spotify.com/api/token"` in `SpotifyOAuthService`

Moving to a new domain means editing three languages. Custom keys also sit in the framework's namespace (`spring.spotify.client-id`, `spring.frontend-url`). A stale `application.properties.bak` still ships in `resources/`.

### A9. Frontend auth state has no single owner

`useAuthenticated()` is called separately in `layout.tsx`, `GetHomePage` (`routes.tsx`) and `pages/Dashboard.tsx`. Each instance runs `ApiBridge.initialize()` and `GET /me` and keeps its own copy of `username`. The Spotify status, by contrast, flows down through `<Outlet context={{ spotify }} />`. The real store is the mutable `ApiBridge.jwt` together with a hand-rolled event bus in `bridge/local_storage.ts`. No route is guarded: `/dashboard`, `/friends` and `/settings` mount for logged-out users and fail inside their own data calls. One `AuthProvider` context plus a guarded route wrapper would give auth a single owner.

### A10. Frontend folders do not match their contents

- `bridge/types/music.ts` holds UI concerns: the `genreColors` and `moodColors` palettes and the pie-grouping function `group_top_moods`. It also holds the types `Artist`, `Album` and `Track`, which nothing imports.
- `bridge/validator.ts` mixes form validation (`validate_email`) with token decoding (`jwt_expired`).
- `bridge/mock_data.ts` is referenced only by a commented-out import.

## Design issues

Most design problems come from responsibilities sitting one layer too high or too low. The result is low cohesion in the central classes and tight coupling between unrelated ones.

### D1. Controllers hold business rules

`FriendsController` works directly against `FriendshipRepository` and `UserRepository`, with `@Transactional` on every handler. Its rules are buried in request-handling code:

- **Request auto-accept.** In `send_request`, if a reverse pending request exists, sending one becomes an accept: `if (friendship.getUser_requested().getId().equals(user_id)) throw ...; friendship.accept_friendship();`.
- **Who may accept or decline.** `require_incoming_request` filters on status and recipient.
- **Who may cancel.** `cancel_request` repeats the same `findBetween(...).filter(...).filter(...)` chain with the roles swapped.

`AuthenticationController.signup` checks for duplicate emails and usernames, builds the `User`, hashes the password, handles the save race and updates the Bloom filter (`username_service.insert`). None of this can be reused from another entry point, such as an admin tool or a test fixture, without going through HTTP. A `FriendshipService` and an `AccountService` would own the rules. The controllers would then only translate requests and responses.

### D2. Services depend on the web layer, and errors are reported four ways

`CurrentUserService.require_user_id` throws `ResponseStatusException(HttpStatus.UNAUTHORIZED, ...)`, so a service imports Spring Web types. Error reporting is inconsistent across endpoints:

- `signup` returns a plain string body: `ResponseEntity.status(HttpStatus.CONFLICT).body("Email already used")`.
- Most handlers throw `ResponseStatusException`.
- `GlobalExceptionHandler` returns `ProblemDetail` for three exception types.
- `login` throws `TokenRefreshException("Authenticated user was not found")`, which maps to **403**, for a problem that has nothing to do with refresh tokens.

The iTunes path adds a fifth idiom, `utils/Expected<T, E>`, while everything else uses `Optional` or exceptions. Pick one error model: domain exceptions in services, mapped once in `GlobalExceptionHandler`.

### D3. The `/me` and `/users/{username}` endpoints are a duplicated surface

`MeController` and `UsersController` each define six top-item endpoints with the same bodies (tracks, artists, artist summary, albums, genres, moods). `UsersController` reaches into another controller for validation (`MeController.validate_limit(limit)`), creating a controller-to-controller dependency. The naming also misleads. `require_viewable_user_id` suggests a visibility check, but it only confirms the caller is logged in and throws the result away:

```java
private Long require_viewable_user_id(String username, UserDetails principal) {
    current_user_service.require_user_id(principal);   // result discarded
    return require_user(username).getId();
}
```

Any authenticated user can read anyone's stats. That is intended for the MVP, so for now only the name needs fixing. One `StatsController` that resolves a "subject user id" (the caller for `/me`, the path user otherwise) would remove six methods.

In the finished product, profiles will be visible to friends only, and users will control visibility through privacy settings. Today that rule has nowhere to go except six copies inside the `UsersController` handlers. Add one seam now, for example `ProfileVisibilityPolicy.can_view(viewer_id, owner_id)`, called by every stats endpoint. For the MVP it returns `true`. Later it can check `FriendshipRepository.findBetween` for an `ACCEPTED` friendship and read a per-user visibility setting, without touching the controllers. Pair it with a `403` (or `404`, to avoid revealing that the account exists) mapped in `GlobalExceptionHandler`, so the frontend's `UserProfile` already handles a "not visible" state.

### D4. `ITunes` has low cohesion

`services/ITunes/ITunes.java` (165 lines) does all of the following:

- Listens for `SpotifyTracksFetchedEvent`.
- Runs two schedulers: `resolve_unmatched_tracks` and `run_next_lookup`.
- Owns the retry policy: `retry_delay` and `MAX_LOOKUP_ATTEMPTS`.
- Implements the three-step matching algorithm in `resolve`.
- Enqueues analysis work: `enqueue_all_unprocessed_tracks`.
- Exposes `public static normalize_title`, which `RecommendationService` calls.
- Defines the `GenericTrack` DTO. Its `duration_milliseconds` and `explicit` fields are filled in but never read.

The class name says nothing about its role. `run_next_lookup` erases types and then casts them back:

```java
final Expected<? extends List<?>, HttpResponse<String>> result = switch(lookup.getEntity_type()) { ... };
...
result.value().forEach(track -> analyzer.enqueue((ITunesTrack)track));
```

Suggested split: `TrackMatcher` (resolve plus title normalisation in a `TitleNormalizer`), `ITunesLookupWorker` (queue, schedule, retry), and an event listener that only adapts Spotify tracks.

### D5. `ITunesDatabase` adds indirection without abstraction

It wraps six repositories one-to-one, its fields are not `final`, and four of its methods have no callers: `get_artists`, `get_artist_album`, `get_album_track`, `is_track_processed`. Several names are misleading:

- `unprocessed_track()` returns a list.
- `next_due_lookup()` delegates to `lookup_repo.find_next_track_due()`, which returns the next lookup of any type, not only tracks.
- `save_service_id_track_id_mapping` is overloaded.

`MusicAnalyzer` ignores the facade and calls `track_repo.find_unprocessed_tracks()` directly. Either commit to the facade as the iTunes persistence port or remove it.

### D6. `ITunesProxy` is not a proxy, and it hides failures

The class is an HTTP client that also persists results: `to_database_model(..., ITunesArtist::new, database::save_artist)`. Fetching, mapping and saving are fused. Its private methods `search_api` and `lookup_api` differ only in the parameter map. Failures lose their cause: `catch (RuntimeException e) { return new Expected.Failure<>(null); }`. A null failure is then reported as "no response" in `ITunes.run_next_lookup`, so a JSON or NPE bug looks like a network outage.

### D7. `RecommendationService.recommend` mixes algorithm with data access

The method is 50 lines that interleave queries, mapping and scoring:

- `find_analyzed_tracks` returns untyped `List<Object[]>`, unpacked with positional casts: `(ITunesTrack)row[0], (ITunesTrackSampleMood)row[1]`.
- `normalized_features` returns an eight-slot positional `double[]`. Seeds and candidates must build it in the same order, and nothing names the dimensions.
- `find_analyzed_tracks_excluding(listened)` loads every analysed track in the catalogue into memory on every request. Cost grows with the catalogue, not the user.

A typed JPQL projection (`record AnalyzedTrack(ITunesTrack t, ITunesTrackSampleMood m)`), a small `FeatureVector` value type and a separate `Scorer` would make the weights and dimensions testable on their own.

### D8. The frontend API contract pushes error handling onto every caller

`bridge/api_bridge.ts` declares `type ApiResponse<T> = Promise<T | Response>`. The result is 17 `instanceof Response` checks across 14 files. Each caller invents its own message, for example `"Failed to load top artists (${artists.status})"` vs `'Unable to load top artists.'` for the same failure. Other problems in the module:

- Boolean flag parameters hide intent at call sites: `post(path, body, only_text = false, require_auth = true)`.
- Token persistence is written twice, in `refresh_if_needed` and `post_token`. Both do `local_storage_set(JWT...)`, `local_storage_set(REFRESH...)` and `ApiBridge.jwt = ...`.

A single `request<T>()` that throws a typed `ApiError`, plus one `store_tokens()` helper, would remove that duplication.

### D9. The API contract is hand-mirrored and inconsistently cased

Backend records and `bridge/types/*.ts` are kept in sync by hand. Casing differs between endpoints: `TopTrack` serialises `artworkUrl` and `playCount`, while `RecommendedTrack` serialises `artwork_url`, `preview_url` and `view_url`. `PendingRequest` uses `sent_at`, while `TokenRefreshRequest` uses `refreshToken`. The frontend copies both styles faithfully (`track.artwork_url` in `RecommendationsWidget`, `artist.artworkUrl` in `ArtistsWidget`). Every new field means re-checking which convention that endpoint follows.

### D10. Frontend widgets duplicate their own data loading

Each widget fetches independently with copy-pasted effect, cancel and error code. That causes redundant requests. `StatsView` loads top artists twice: `useTopArtistsSummary` asks for 5, then `ArtistsWidget` asks for 10. On top of that come 5 more per-artist `top_artist_summary` calls, an N+1 pattern that would be better served by one backend endpoint. Title ownership is also inconsistent. `ArtistsWidget`, `TracksWidget` and `RecommendationsWidget` take a `hideTitle` prop, while `StatsView` renders the headings for `GenreWidget` and `MoodWidget` itself. `AlbumsWidget` has no `username` prop, so it cannot appear on a friend's profile (and in practice it is never rendered).

## Code quality issues

The line-level code is mostly readable, with good use of records, `Optional` and early returns. The recurring problems are inconsistent naming, copy-paste, a few overgrown methods and several latent bugs hidden in unused or rarely exercised code.

### Q1. Inconsistent naming

| Where | Inconsistency | Example |
| --- | --- | --- |
| Java method names | 83 snake\_case vs 29 camelCase public methods | `CurrentUserService.require_user_id` vs `SpotifySessionService.getUsersValidAccessToken(Long user_id)`, which also mixes camelCase and snake\_case in one signature |
| Same endpoint, two names | Handler names differ per controller | `MeController.topTracks` vs `UsersController.top_tracks` |
| Fields and injection | Naming and constructor style vary per class | `user_repository` with Lombok `@RequiredArgsConstructor` (`FriendsController`) vs `spotifyApiClient` with a hand-written constructor (`SpotifyApiController`) |
| Entity accessors | snake\_case fields give hybrid Lombok names | `setPassword_hash`, `getUser_requested`, `getAccess_token`, `getTrack_uri` |
| Repository methods | Derived queries vs custom queries | `findByEmail`, `findBetween`, `findAllForUser` vs `find_top_tracks`, `insert_if_absent` |
| Enum constants | Three styles | `Friendship.Status.PENDING`, `ITunesLookupStatus.pending`, `ITunesEntity.musicArtist` |
| Frontend state setters | Both styles inside one feature | `set_search`, `set_acting_id` (`Friends.tsx`) vs `setFriends`, `setError` (`useFriends.ts`) |
| Frontend files and functions | snake\_case vs camelCase modules | `api_bridge.ts`, `local_storage_get`, `group_top_moods` vs `useFriends.ts`, `getGenreColor`, `spotifySearchUrl` |
| Abbreviations | Short names for important values | `Features.SR`, `TEMPO_WIN`, `Vibesnet.to_analytics(float[] l)`, `Fetch.encode_params` `evalue` / `evalue_str`, lambda `p` throughout `TopItemsService` |

Some names are actively misleading:

- **`group_top_moods`, `OTHER_MOOD`, `TOP_MOOD_SLICES`** (`bridge/types/music.ts`) are also used by `GenreWidget` to group genres.
- **Two different "energy" values.** In `ITunesTrackSampleMood`, `this.energy = mood.energy()` (an RMS value from `MoodDetector`) and `this.arousal = analytics.energy()` (Vibesnet's energy).
- **`ActionButton` and `RelationshipAction`** in `Friends.tsx` are PascalCase like components but are called as plain functions, `{ActionButton(friend.id, "Remove", remove)}`. They are recreated on every render and cannot use hooks.
- **`GetHomePage`** (`routes.tsx`) is a component named like a getter.
- **`validInput(input, validator: boolean)`** (`Signup.tsx`) uses a boolean to choose between email and password validation.
- **`ITunesLookupRepository.find_next_track_due`** returns the next lookup of any entity type.
- **Column labels** say `'Artists'` for a single artist name in `ArtistsWidget`.

### Q2. Duplicated code

| Duplicate | Locations | Consolidate into |
| --- | --- | --- |
| `limit` 1–50 validation | `MeController.validate_limit`, inline in `RecommendationController.getRecommendations`, inline in `SpotifyApiController.getRecentlyPlayed` | `@Min(1) @Max(50)` on the parameter, or one shared validator |
| Username rule and message | `Validator.USERNAME_REGEX`, `AuthenticationController.SignupRequest` message, `frontend/src/bridge/validator.ts` regex and `USERNAME_ERROR` | One backend source; the frontend reads the server's message |
| Password minimum 8 | `@Size(min = 8, ...)` twice in `AuthenticationController` (both misspell "charcters"), and `validate_password` | One constant |
| Top-track and top-album JPQL | `SpotifyRecentlyPlayedRepository.find_top_tracks` vs `find_top_tracks_by_artist`, and `find_top_albums` vs `find_top_albums_by_artist`: about 400 characters each, differing by one `AND p.artist_uri = ?2` | One query with an optional artist filter |
| Six top-item endpoints | `MeController` and `UsersController` | One `StatsController` (see D3) |
| Spotify GET boilerplate | `SpotifyApiClient.getCurrentlyPlaying` and `getRecentlyPlayed` re-implement the private `get(...)` helper | Extend `get` to take query parameters |
| First-artist extraction | `track.artists() == null \|\| track.artists().isEmpty() ? null : track.artists().get(0)` in `SpotifyRecentlyPlayed` and `ITunes.to_generic_track` | `SpotifyTrack.primary_artist()` |
| iTunes request builders | `ITunesProxy.search_api` and `lookup_api` | One `call_api(path, params, type)` |
| Clamping | `RecommendationService.clamp_01` and `Vibesnet.clip01` | One math utility |
| Brightness formula | `Math.min(spectral_centroid / 5000.0, 1.0)` computed in both `MoodClassifier.classify` and `detect_mood` | Compute once and pass it in |
| Pie widgets | `GenreWidget.tsx` and `MoodWidget.tsx`: the diff is only the nouns | One `BreakdownWidget` taking a loader and a chart type |
| Table widgets | `ArtistsWidget`, `AlbumsWidget`, `TracksWidget`, `RecommendationsWidget`: the same `useEffect`, `cancelled` flag, error state and `MAX_ROWS < x ? MAX_ROWS : x` | A `useApiData(loader, deps)` hook plus `Math.min` |
| Page gutter | `style={{ paddingLeft: '10%', paddingRight: '10%' }}` in `StatsView.tsx` and `Friends.tsx`, but `sm:px-[10%]` in `Dashboard.tsx` | One layout class |
| Token storage | `ApiBridge.refresh_if_needed` and `ApiBridge.post_token` | `store_tokens()` |

### Q3. Overly complex or opaque methods

- **`ITunes.resolve`** has four guard returns, plus a mutable `waiting` flag set inside two separate loops and checked after each. The three matching stages (artist → album → song) are implicit. Extracting `artists_ready()`, `albums_ready()` and `find_track()` would make the stages readable.
- **`MoodClassifier.detect_mood`** takes six parameters and is a ladder of hard-coded thresholds (`80 <= tempo && tempo <= 145 && energy > 0.8`, `zero_crossing_rate > 0.25`). It reassigns its own parameter (`tempo = tempo * 2.0;`) and contains redundant branches: `if (energy < 0.30) return ..."Atmospheric/Textural"; if (energy < 0.50) return ..."Atmospheric/Textural";`. `REFERENCE_MOODS` (a `Map`) and `REFERENCE_ORDER` (an array) must be kept in sync by hand. A rule table, such as a list of `(tempo range, energy range, label)` records, would be easier to read and tune.
- **`AudioDecoder.decode_skip_intro`** encodes its intro-skipping policy in unnamed numbers (`> 60`, `30.0`, `* 0.25`).
- **`RecommendationService.recommend`**: see D7.
- **`Signup.tsx`.** Every keystroke in the email or password field calls `validInput`, which then calls `validUser(username)`, a network round trip to `/auth/username-check`. All three fields share one `error` state, so messages overwrite each other. The file also uses Allman braces and no semicolons, unlike every other file.

### Q4. Latent bugs and unclear logic

- **`utils/SharedRateLimitBudget` guards the same fields with two locks.** `tick()` uses `synchronized(lock)`, while `reserve()`, `release()` and `set_backoff()` are `synchronized` methods that lock `this`. Also, `refill_interval_seconds = 60 / requests_per_minute` rounds down to 0 above 60 requests per minute, which makes `scheduleAtFixedRate` throw. In `utils/RateLimiter`, `scheduler` is created and shut down but never used. No production code references either class; only `RateLimiterTest` does.
- **`utils/Fetch` loses errors.** `send_request` swallows `InterruptedException` without restoring the interrupt flag (`download` handles this correctly). It returns `null` on I/O failure, and `request_json` then calls `response.body()` on that null. The resulting NPE is caught as a generic `RuntimeException` in `ITunesProxy.get_api`.
- **`MusicAnalyzer.extension`** checks `if(path == null) return "";` and then re-tests `path == null ? -1 : ...` on the next line.
- **`Friends.tsx` `run_friendship_action`** sets `acting_id`, awaits the action and clears it without `try/finally`. If the action rejects, the row stays disabled.
- **`useAuthenticated`** returns silently on `if(me instanceof Response) return;`, leaving `username` as `""` with no error state.
- **`TopArtistsInteractive.tsx`** has `className="p2 ..."`; `p2` is not a utility class, so `p-2` was probably intended. Each artist image has the same `alt="artist-image"`.
- **Route casing.** `layout.tsx` links to `"/Login"` and `"/Signup"`, but `routes.tsx` declares `'/login'` and `'/signup'`.
- **Logging.** `InterludeApplication.run` writes `System.out.println("Ready...")`, while every service uses `@Slf4j`.
- **Time types.** `Friendship` and `SpotifySession` use `Instant`, while `ITunesTrack`, `ITunesCollection` and `ITunesTrackSampleMood` use `LocalDateTime` for `created_at` and `release_date`. Every column is `TIMESTAMP WITH TIME ZONE`, so `LocalDateTime` is the wrong type, and `release_date` can be stored at the wrong moment (see *Fixing the time types* below).
- **Styling and formatting.** Inline style objects in `Table.tsx` and `TopArtistsInteractive.tsx` sit beside Tailwind classes elsewhere. Indentation is tabs in `Friends.tsx`, `useSpotifyStatus.ts` and `Settings.tsx`, 2 spaces in the widgets, and 4 spaces in `api_bridge.ts` and `useFriends.ts`. `Friends.tsx` line 66 mixes spaces into a tab-indented file.

#### Fixing the time types

Use `Instant` for every timestamp, and convert to local time only in the frontend. All timestamp columns in the migrations are already `TIMESTAMP WITH TIME ZONE` (an exact moment), and `Instant` is the Java type that matches. `LocalDateTime` has no zone, so Hibernate fills in the server's default time zone when it saves one. The same code can then store different moments depending on where it runs.

The real bug is in `Utils.parse_release_date`, which calls `OffsetDateTime.parse(release_date).toLocalDateTime()`. iTunes sends values such as `2019-03-29T07:00:00Z`, and `toLocalDateTime()` drops the `Z` (UTC). Hibernate then saves the remaining wall-clock time as if it were in the server's zone. A Docker container usually runs in UTC, so nothing breaks today. On a machine set to America/Phoenix, every release date would be stored 7 hours late.

1. Change `created_at`, `modified_at` and `release_date` from `LocalDateTime` to `Instant` in `ITunesTrack`, `ITunesCollection`, `ITunesTrackSampleMood` and any other `models/itunes` entity still using it. `@CreationTimestamp` and `@UpdateTimestamp` work with `Instant` unchanged.
2. Keep the offset when parsing:

```java
public static Instant parse_release_date(String release_date) {
    if (release_date == null || release_date.isBlank()) return null;
    return OffsetDateTime.parse(release_date).toInstant();
}
```

3. Pin the JDBC session to UTC in `application.yml`, under `spring.jpa.properties`, so the server's time zone never matters:

```yaml
hibernate.jdbc.time_zone: UTC
```

4. No Flyway migration is needed, because the column types are already correct. If production has always run in a UTC container, the existing rows are correct too. Any `release_date` written from a machine in another zone is shifted by that zone's offset; since the data comes from iTunes, re-fetching it is simpler than repairing it.
5. Format times only in the browser. Jackson serialises `Instant` as an ISO-8601 string ending in `Z` by default, and the frontend already formats it locally (`new Date(value).toLocaleDateString()` in `Friends.tsx`).

One option to weigh: a release date is really a calendar date, and iTunes pads it with a time. If the app only ever shows the day, `LocalDate` with a `DATE` column is cleaner, but it needs a migration. `Instant` is simpler and already correct.

### Q5. Dead and vestigial code

| Item | Location | Note |
| --- | --- | --- |
| `RateLimiter`, `SharedRateLimitBudget` | `backend/.../utils/` | Only referenced by tests; contains the locking bug above |
| `get_artists`, `get_artist_album`, `get_album_track`, `is_track_processed` | `services/ITunes/ITunesDatabase.java` | No callers |
| `find_artwork` and `ServiceIdArtwork` | `repositories/itunes/ServiceIdToITunesTrackRepo.java` | No callers |
| `ITunesTrackRepository.findByCollection_idAndName`, `ITunesCollectionRepository.findByArtist_idAndCleanedName` | `repositories/itunes/` | Reached only through the unused `ITunesDatabase` methods |
| `User.spotify_token` and its column | `models/User.java`, `V2__create_user_tables.sql` | Superseded by `SpotifySession`; never read or written |
| `GenericTrack.duration_milliseconds`, `GenericTrack.explicit` | `services/ITunes/ITunes.java` | Populated, never read |
| `AlbumsWidget` | `frontend/src/components/table/AlbumsWidget.tsx` | Never rendered |
| `mock_data.ts` | `frontend/src/bridge/` | Only a commented-out import |
| `Artist`, `Album`, `Track` types | `frontend/src/bridge/types/music.ts` | Never imported |
| `application.properties.bak` | `backend/src/main/resources/` | Stale configuration copy |

## Security risks

Three issues (S1–S3) are serious enough to fix before real users sign up, ahead of any refactoring: the exposed database port, the login token in a URL, and the long-lived tokens in localStorage. Findings are ordered by severity. I found these by reading the code and the deployment files; nothing was tested against the running app.

### S1. Postgres is exposed on every host interface

**Severity: High.** `docker-compose.yml` publishes the database with `ports: - "5432:5432"`. Docker opens that port directly, so a host firewall like ufw doesn't block it. The example credentials in `.env.example` are `myuser` / `changeme`. Anyone who reaches the port gets password hashes and Spotify tokens. Remove the `ports` entry (the backend uses the internal Docker network), or bind it to `127.0.0.1:5432:5432`.

### S2. The login JWT is sent in a URL

**Severity: High.** To start the Spotify connection, `ApiBridge.spotify_login_url()` builds `/auth/spotify/login?token=...`, which the backend reads through `CurrentUserService.require_user_id(String jwt)`. The token ends up in browser history and in the proxy's nginx access logs. Replace this with an authenticated `POST` that returns the Spotify authorization URL, with the state and user id kept on the server.

### S3. Long-lived tokens are kept in localStorage

**Severity: High.** `bridge/api_bridge.ts` keeps both the access token and the 24-hour refresh token in localStorage. Several things make a leak worse:

- **No rotation.** `AuthenticationController.refresh_token` returns the same token, so the refresh token is never replaced.
- **Plain-text storage.** `models/RefreshToken.token` is stored unhashed.
- **No Content-Security-Policy.** `frontend/nginx.conf` doesn't send the header.

One XSS bug or database leak therefore gives a full day of account access. Move the refresh token to an `HttpOnly` cookie, issue a new one on every refresh, store only its hash, and add a CSP header.

### S4. Authentication endpoints have no rate limiting

**Severity: Medium.** `SecurityConfiguration` marks `/auth/**` as `permitAll()`, and login, signup and the username check have no rate limiting, so passwords can be guessed by brute force. The endpoints also confirm which accounts exist: `/auth/username-check` reveals usernames, and signup's `"Email already used"` reveals emails. Throttle per IP and per account on `/auth/**`, and give generic signup errors.

### S5. Sentry is set to send personal data

**Severity: Medium.** `application.yml` sets `sentry.send-default-pii: true`. As far as I know, this makes the SDK include IP addresses and request details it would normally strip, which can include auth headers and the URL in S2. Set it to `false` unless it is needed.

### S6. Spotify tokens are stored in plain text

**Severity: Medium.** `models/spotify/SpotifySession` (the `spotify_session` table) holds users' Spotify access and refresh tokens unencrypted, giving ongoing access to their listening data if the database leaks. Encrypt the token columns. Closing S1 also limits the exposure.

### S7. Outbound requests have no timeouts or size limits

**Severity: Low.** `utils/Fetch` uses a default client (`HttpClient.newHttpClient()`), and `download` accepts a file of any size. A slow or huge preview file can stall the single analysis thread or fill the disk. Set connect and request timeouts and a maximum download size.

### S8. The Spotify OAuth state is kept in a server session

**Severity: Low.** `SpotifyOAuthController` stores the state in an `HttpSession`, even though security is configured with `SessionCreationPolicy.STATELESS`. During `docker rollout`, the callback can reach the other backend instance and fail. Store the state in the database with an expiry.

### S9. Every SQL statement is written to the production logs

**Severity: Low.** `application.yml` sets `spring.jpa.show-sql: true` for every environment. Enable it only in a dev profile.

### S10. The deploy example logs in as root

**Severity: Low.** `.secrets.example` sets `VPS_USER=root`, so deployments log in to the server as root. Use a separate deploy user limited to Docker.

### What is already done well

- **SQL injection.** I found none; every query, native ones included, uses bound parameters.
- **OAuth state.** It is random (`SecureRandom`) and checked on the callback.
- **Passwords.** They are hashed with BCrypt.
- **Friend endpoints.** They check that the caller is part of the friendship.
- **CORS.** Only listed origins are allowed.
- **Proxy ports.** The public proxy ports are bound to `127.0.0.1`.
- **Command injection.** `AudioDecoder` starts ffmpeg with a plain argument list, not a shell, so file names cannot inject commands.

Open stats and user listing are intended for the MVP (see D3).

## Prioritized recommendations

The order is cheapest-first among changes that unblock later ones. Steps 1–3 can land in a single sprint, and they make every later refactor smaller.

1. **Delete the dead code in Q5.** This removes about 200 Java lines and two frontend files, including a class with a concurrency bug, before anyone builds on it. Drop `User.spotify_token` with a new Flyway migration rather than by editing `V2`.
2. **Agree on a style guide and apply it mechanically.** Pick camelCase for Java members and lowerCamel for TS functions and state setters. Use lowercase package names, one indentation style per language, and one JSON casing for every response record (pick `artworkUrl` or `artwork_url` and change `RecommendedTrack` or `TopTrack` to match). Rename the misleading names in Q1: `group_top_moods` → `group_top_slices`, `require_viewable_user_id` → `require_user_id_by_username`, `find_next_track_due` → `find_next_due_lookup`, `ITunesProxy` → `ITunesApiClient`.
3. **Pick one error model.** Services throw domain exceptions (`UserNotFoundException`, `FriendRequestNotFoundException`, `DuplicateAccountException`). `GlobalExceptionHandler` maps each to a `ProblemDetail` once. Remove `ResponseStatusException` from `CurrentUserService`. On the frontend, make `ApiBridge.request` throw a typed `ApiError`, which removes all 17 `instanceof Response` checks.
4. **Move business rules out of controllers.** Introduce `FriendshipService` (send, accept, decline, cancel, remove, list) and `AccountService` (signup and login). Merge `MeController` and `UsersController` into one `StatsController`. Route every stats read through the single visibility check described in D3. Replace the three limit checks with `@Min(1) @Max(50)`.
5. **Break up `ITunes`, and give the pipeline one entry point.** Split it into `TrackMatcher`, `TitleNormalizer` and `ITunesLookupWorker`. Inject `ITunesApiClient` instead of calling `new`. Move event publishing out of `SpotifyApiClient` into `SpotifyListeningHistoryService`. Delete one of the two startup enqueue paths (`InterludeApplication.run` or `MusicAnalyzer.enqueue_unprocessed`). Move `/` and `/health` out of `InterludeApplication`.
6. **Decouple entities from external DTOs and from each other's tables.** Add mappers in the Spotify and iTunes integration packages. Move the cross-subsystem joins (`find_top_genres`, `find_top_moods`, `find_unmatched_spotify_tracks`, and the `RecommendationService` queries) into one read-model query service. Replace `List<Object[]>` with a typed projection.
7. **Reorganize by feature.** Once steps 4–6 have made the boundaries clear, move to feature packages (`auth`, `friends`, `spotify`, `itunes`, `analysis`, `stats`). Split `models/` into `entity`, `dto` and `event` within each feature.
8. **Consolidate frontend state and fetching.** Add an `AuthProvider` context and a guarded-route wrapper. Add a `useApiData(loader, deps)` hook and replace the copied fetch logic in the table and pie widgets, merging `GenreWidget` and `MoodWidget`. Move colour palettes out of `bridge/types` into `components/charts`. Add a backend endpoint that returns the top artists with their summaries, replacing the 1 + 5 calls in `useTopArtistsSummary`.
9. **Centralize configuration.** Move hostnames into `VITE_API_URL` and a CORS origins property. Move Spotify and iTunes base URLs into `@ConfigurationProperties` classes outside the `spring.` namespace. Delete `application.properties.bak`.
10. **Make the mood classifier and recommender data-driven.** Turn `MoodClassifier.detect_mood` into a rule table and remove its redundant branches. Give the recommender a named `FeatureVector`. Name the thresholds in `AudioDecoder.decode_skip_intro`.
