package org.example.demo1.spotify;

import com.google.gson.*;
import okhttp3.*;

import java.awt.Desktop;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class SpotifyClient {
    private static final String TOKEN_URL = "https://accounts.spotify.com/api/token";
    private static final String AUTHORIZE_URL = "https://accounts.spotify.com/authorize";
    private static final String API_BASE = "https://api.spotify.com/v1";
    private final String clientId;
    private final String clientSecret;
    public final OkHttpClient client = new OkHttpClient();
    private final Gson gson = new Gson();

    private String accessToken;
    private String refreshToken;
    private long tokenExpiry = 0L;

    public SpotifyClient(String clientId, String clientSecret) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public String getClientCredentialsToken() throws Exception {
        String creds = Credentials.basic(clientId, clientSecret);
        RequestBody body = new FormBody.Builder().add("grant_type", "client_credentials").build();
        Request req = new Request.Builder().url(TOKEN_URL).header("Authorization", creds).post(body).build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful()) throw new RuntimeException("Token request failed: " + resp.code());
            JsonObject json = JsonParser.parseString(resp.body().string()).getAsJsonObject();
            return json.get("access_token").getAsString();
        }
    }

    public String getAuthorizationUrl(String redirectUri, String state) {
        String scope = URLEncoder.encode("user-read-private user-read-email playlist-read-private playlist-read-collaborative user-library-read user-read-playback-state streaming", StandardCharsets.UTF_8);
        return AUTHORIZE_URL + "?client_id=" + clientId +
                "&response_type=code" +
                "&redirect_uri=" + URLEncoder.encode(redirectUri, StandardCharsets.UTF_8) +
                "&scope=" + scope +
                "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8);
    }

    public void requestAccessTokenWithCode(String code, String redirectUri) throws Exception {
        RequestBody body = new FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", redirectUri)
                .build();

        String creds = Credentials.basic(clientId, clientSecret);
        Request req = new Request.Builder().url(TOKEN_URL).header("Authorization", creds).post(body).build();

        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful()) throw new RuntimeException("Token exchange failed: " + resp.code());
            JsonObject json = JsonParser.parseString(resp.body().string()).getAsJsonObject();
            this.accessToken = json.get("access_token").getAsString();
            this.refreshToken = json.has("refresh_token") ? json.get("refresh_token").getAsString() : this.refreshToken;
            int expiresIn = json.has("expires_in") ? json.get("expires_in").getAsInt() : 3600;
            this.tokenExpiry = System.currentTimeMillis()/1000 + expiresIn - 30;
        }
    }

    public void refreshAccessTokenIfNeeded() throws Exception {
        if (accessToken == null || System.currentTimeMillis()/1000 >= tokenExpiry) {
            if (refreshToken == null) throw new RuntimeException("No refresh token available");
            RequestBody body = new FormBody.Builder()
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", refreshToken)
                    .build();
            String creds = Credentials.basic(clientId, clientSecret);
            Request req = new Request.Builder().url(TOKEN_URL).header("Authorization", creds).post(body).build();
            try (Response resp = client.newCall(req).execute()) {
                if (!resp.isSuccessful()) throw new RuntimeException("Refresh failed: " + resp.code());
                JsonObject json = JsonParser.parseString(resp.body().string()).getAsJsonObject();
                this.accessToken = json.get("access_token").getAsString();
                int expiresIn = json.has("expires_in") ? json.get("expires_in").getAsInt() : 3600;
                this.tokenExpiry = System.currentTimeMillis()/1000 + expiresIn - 30;
            }
        }
    }

    public List<String> getUserPlaylists() throws Exception {
        refreshAccessTokenIfNeeded();
        Request req = new Request.Builder().url(API_BASE + "/me/playlists?limit=50")
                .header("Authorization", "Bearer " + accessToken).build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful()) throw new RuntimeException("Spotify API error: " + resp.code());
            JsonObject json = JsonParser.parseString(resp.body().string()).getAsJsonObject();
            List<String> out = new ArrayList<>();
            for (var e : json.getAsJsonArray("items")) {
                JsonObject p = e.getAsJsonObject();
                out.add(p.get("name").getAsString() + " — " + p.get("id").getAsString());
            }
            return out;
        }
    }

    public List<PlaylistTrack> getPlaylistTracks(String playlistId) throws Exception {
        refreshAccessTokenIfNeeded();
        Request req = new Request.Builder().url(API_BASE + "/playlists/" + playlistId + "/tracks?limit=100")
                .header("Authorization", "Bearer " + accessToken).build();
        try (Response resp = client.newCall(req).execute()) {
            if (!resp.isSuccessful()) throw new RuntimeException("Spotify API error: " + resp.code());
            JsonObject json = JsonParser.parseString(resp.body().string()).getAsJsonObject();
            List<PlaylistTrack> out = new ArrayList<>();
            for (var e : json.getAsJsonArray("items")) {
                JsonObject track = e.getAsJsonObject().getAsJsonObject("track");
                if (track == null) continue;
                String name = track.get("name").getAsString();
                String preview = track.has("preview_url") && !track.get("preview_url").isJsonNull() ? track.get("preview_url").getAsString() : null;
                out.add(new PlaylistTrack(name, preview));
            }
            return out;
        }
    }

    public static void playPreviewUrl(String previewUrl) throws Exception {
        if (previewUrl == null || previewUrl.isEmpty()) throw new IllegalArgumentException("No preview URL");
        if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(previewUrl));
        else Runtime.getRuntime().exec(new String[]{"cmd", "/c", "start", previewUrl});
    }

    public void setRefreshTokenValue(String spotifyRefreshTokenPersist) {
    }

    public static class PlaylistTrack {
        public final String name;
        public final String previewUrl;
        public PlaylistTrack(String name, String previewUrl) { this.name = name; this.previewUrl = previewUrl; }
    }

    public String getAccessTokenValue() { return accessToken; }
    public String getRefreshTokenValue() { return refreshToken; }
}
