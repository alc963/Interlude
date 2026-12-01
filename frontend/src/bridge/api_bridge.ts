import { local_storage_get, local_storage_remove, local_storage_set } from "./local_storage";
import type { AuthTokenResponse, LoginRequest, LoginResponse, MeResponse, SignupRequest, SignupResponse, UsernameCheckResponse } from "./types/auth";
import { jwt_expired } from "./jwt";
import type { CurrentlyPlayingResponse, RecentlyPlayedRequest, RecentlyPlayedResponse } from "./types/spotify";
import type { RecommendationsRequest, RecommendationsResponse, TopAlbumsResponse, TopArtistSummariesRequest, TopArtistSummariesResponse, TopArtistsResponse, TopGenresResponse, TopItemsRequest, TopMoodsResponse, TopTracksResponse } from "./types/interlude";
import type { FriendRequestResponse, FriendResponse, PendingRequestsResponse } from "./types/friends";
import type { UserResponse } from "./types/users";

type ApiResponse<T> = Promise<T | Response>;

function clean_request(request: Record<string, unknown>): Record<string, string> {
    return Object.fromEntries(
        Object.entries(request)
            .filter(([, value]) => value !== undefined)
            .map(([key, value]) => [key, String(value)])
    );
}

function top_path(username?: string): string {
    return username === undefined ? "/me/top" : `/users/${encodeURIComponent(username)}/top`;
}

export const JWT_LOCAL_STORAGE_KEY: string = "JWT";
export const REFRESH_TOKEN_LOCAL_STORAGE_KEY: string = "refreshToken";
export const BASE_URL: string =
    window.location.hostname === "interlude.sumii.me"
        ? "https://iapi.sumii.me"
        : "http://127.0.0.1:8082";

function clear_auth() {
    ApiBridge.jwt = null;
    local_storage_remove(REFRESH_TOKEN_LOCAL_STORAGE_KEY);
    local_storage_remove(JWT_LOCAL_STORAGE_KEY);
};

// concurrent callers share one refresh, so a new JWT is only announced once
let pending_refresh: Promise<boolean> | null = null;

export const ApiBridge = {
    jwt: null as string | null,

    // returns true if JWT was loaded or refreshed
    async initialize(): Promise<boolean> {
        const local_jwt = local_storage_get(JWT_LOCAL_STORAGE_KEY);
        if (local_jwt && !jwt_expired(local_jwt)) {
            ApiBridge.jwt = local_jwt;
            return true;
        }

        return await ApiBridge.refresh_if_needed();
    },

    async refresh_if_needed(force = false): Promise<boolean> {
        const stored_jwt = local_storage_get(JWT_LOCAL_STORAGE_KEY);
        if (!force && stored_jwt && !jwt_expired(stored_jwt)) {
            ApiBridge.jwt = stored_jwt;
            return true;
        }

        pending_refresh ??= ApiBridge.refresh().finally(() => { pending_refresh = null; });
        return await pending_refresh;
    },

    async refresh(): Promise<boolean> {
        const refresh_token = local_storage_get(REFRESH_TOKEN_LOCAL_STORAGE_KEY);
        if (!refresh_token) {
            clear_auth();
            return false;
        }

        try {
            const response = await fetch(`${BASE_URL}/auth/refreshtoken`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ refreshToken: refresh_token }),
            });

            if (!response.ok) {
                clear_auth();
                return false;
            }

            const tokens = await response.json() as AuthTokenResponse;
            local_storage_set(JWT_LOCAL_STORAGE_KEY, tokens.accessToken);
            local_storage_set(REFRESH_TOKEN_LOCAL_STORAGE_KEY, tokens.refreshToken);
            ApiBridge.jwt = tokens.accessToken;
            return true;
        } catch {
            clear_auth();
            return false;
        }
    },

    async fetch_with_auth(send: () => Promise<Response>, require_auth: boolean): Promise<Response> {
        if (require_auth) {
            const refreshed = await ApiBridge.refresh_if_needed();
            if (!refreshed && ApiBridge.jwt === null) {
                return new Response(null, { status: 401, statusText: "Unauthorized" });
            }
        }

        let response = await send();
        if (require_auth && response.status === 401) {
            const refreshed = await ApiBridge.refresh_if_needed(true);
            if (refreshed) {
                response = await send();
            }
        }
        return response;
    },

    async get<Res>(path: string, params: Record<string, string> = {}, require_auth = true): ApiResponse<Res> {
        const query = new URLSearchParams(params).toString();
        const response = await ApiBridge.fetch_with_auth(() => fetch(`${BASE_URL}${path}${query ? `?${query}` : ""}`, {
            headers: ApiBridge.auth_headers(),
            credentials: "include"
        }), require_auth);

        if (!response.ok || response.status === 204) return response;
        return await response.json();
    },

    async post<Req, Res>(path: string, body: Req, only_text = false, require_auth = true): ApiResponse<Res> {
        const response = await ApiBridge.fetch_with_auth(() => fetch(`${BASE_URL}${path}`, {
            method: "POST",
            headers: { "Content-Type": "application/json", ...ApiBridge.auth_headers() },
            body: JSON.stringify(body),
        }), require_auth);

        if (!response.ok || response.status === 204) return response;
        if (only_text) return await response.text() as Res;
        return await response.json();
    },

    async delete<Res>(path: string, require_auth = true): ApiResponse<Res> {
        const response = await ApiBridge.fetch_with_auth(() => fetch(`${BASE_URL}${path}`, {
            method: "DELETE",
            headers: ApiBridge.auth_headers(),
        }), require_auth);

        if (!response.ok || response.status === 204) return response;
        return await response.json();
    },

    async post_token<Req>(path: string, body: Req): Promise<AuthTokenResponse | Response> {
        const response = await fetch(`${BASE_URL}${path}`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(body),
        });

        if (!response.ok) return response;

        const tokens = await response.json() as AuthTokenResponse;
        local_storage_set(JWT_LOCAL_STORAGE_KEY, tokens.accessToken);
        local_storage_set(REFRESH_TOKEN_LOCAL_STORAGE_KEY, tokens.refreshToken);
        ApiBridge.jwt = tokens.accessToken;
        return tokens;
    },

    async signup(request: SignupRequest): ApiResponse<SignupResponse> {
        return await ApiBridge.post_token("/auth/signup", request);
    },
    async login(request: LoginRequest): ApiResponse<LoginResponse> {
        return await ApiBridge.post_token("/auth/login", request);
    },

    logout(): void {
        const refresh_token = local_storage_get(REFRESH_TOKEN_LOCAL_STORAGE_KEY);
        // Clear local auth first so server revocation never blocks navigation.
        clear_auth();

        if (refresh_token) {
            void fetch(`${BASE_URL}/auth/logout`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({ refreshToken: refresh_token }),
            }).then((response) => {
                if (!response.ok) {
                    console.error(`Server logout failed with status ${response.status}; local session was cleared.`);
                }
            }).catch((error: unknown) => {
                console.error("Could not notify the server during logout; local session was cleared.", error);
            });
        }
    },

    me(): ApiResponse<MeResponse> {
        return ApiBridge.get<MeResponse>("/me");
    },

    async username_check(username: string): ApiResponse<UsernameCheckResponse> {
        return await ApiBridge.get("/auth/username-check", { username }, false);
    },

    auth_headers(): Record<string, string> {
        return ApiBridge.jwt ? { Authorization: `Bearer ${ApiBridge.jwt}` } : {};
    },

    spotify_login_url() {
        const query = new URLSearchParams({ token: ApiBridge.jwt ?? "" }).toString();
        return `${BASE_URL}/auth/spotify/login?${query}`;
    },

    spotify_login() {
        window.location.assign(ApiBridge.spotify_login_url());
    },

    spotify_currently_playing() {
        return ApiBridge.get<CurrentlyPlayingResponse>("/spotify/currently-playing");
    },

    spotify_recently_played(request: RecentlyPlayedRequest = {}) {
        return ApiBridge.get<RecentlyPlayedResponse>("/spotify/recently-played", clean_request(request));
    },
    
    top_tracks(request: TopItemsRequest = {}, username?: string) {
        return ApiBridge.get<TopTracksResponse>(`${top_path(username)}/tracks`, clean_request(request));
    },

    top_artists(request: TopItemsRequest = {}, username?: string) {
        return ApiBridge.get<TopArtistsResponse>(`${top_path(username)}/artists`, clean_request(request));
    },

    top_albums(request: TopItemsRequest = {}, username?: string) {
        return ApiBridge.get<TopAlbumsResponse>(`${top_path(username)}/albums`, clean_request(request));
    },

    // top artists with each one's top tracks and albums, in a single request
    top_artist_summaries(request: TopArtistSummariesRequest = {}, username?: string) {
        return ApiBridge.get<TopArtistSummariesResponse>(`${top_path(username)}/artists/summaries`, clean_request(request));
    },

    // returns every mood the user has listened to, so the chart can fold the tail into "Other"
    top_moods(username?: string): ApiResponse<TopMoodsResponse> {
        return ApiBridge.get<TopMoodsResponse>(`${top_path(username)}/moods`);
    },

    top_genres(username?: string): ApiResponse<TopGenresResponse> {
        return ApiBridge.get<TopGenresResponse>(`${top_path(username)}/genres`);
    },

    recommendations(request: RecommendationsRequest = {}) {
        return ApiBridge.get<RecommendationsResponse>("/recommendations", clean_request(request));
    },

    friends() {
        return ApiBridge.get<FriendResponse[]>("/friends");
    },

    friend(id: number) {
        return ApiBridge.get<FriendResponse>(`/friends/${id}`);
    },

    friend_remove(id: number) {
        return ApiBridge.delete<void>(`/friends/${id}`);
    },

    friend_requests() {
        return ApiBridge.get<PendingRequestsResponse>("/friends/requests");
    },

    friend_request_send(id: number) {
        return ApiBridge.post<undefined, FriendRequestResponse>(`/friends/request/${id}`, undefined);
    },

    friend_request_accept(id: number) {
        return ApiBridge.post<undefined, FriendResponse>(`/friends/request/accept/${id}`, undefined);
    },

    friend_request_decline(id: number) {
        return ApiBridge.post<undefined, void>(`/friends/request/decline/${id}`, undefined);
    },

    friend_request_cancel(id: number) {
        return ApiBridge.post<undefined, void>(`/friends/request/cancel/${id}`, undefined);
    },

    users() {
        return ApiBridge.get<UserResponse[]>("/users");
    },

    user_by_username(username: string) {
        return ApiBridge.get<UserResponse>(`/users/name/${encodeURIComponent(username)}`);
    },

    user(id: number) {
        return ApiBridge.get<UserResponse>(`/users/${id}`);
    },
};
