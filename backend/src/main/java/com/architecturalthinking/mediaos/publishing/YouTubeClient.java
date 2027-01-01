package com.architecturalthinking.mediaos.publishing;

import com.architecturalthinking.mediaos.publishing.PublishingException.Kind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Google sign-in for one YouTube channel, resumable upload and status. Uploads are private until their time. */
@Component
class YouTubeClient {
    static final String UPLOAD_SCOPE = "https://www.googleapis.com/auth/youtube.upload";
    static final String READ_SCOPE = "https://www.googleapis.com/auth/youtube.readonly";
    /** A dead refresh token: the Director has to connect the channel again. */
    static final String RECONNECT = "YouTube is disconnected. Connect the channel again.";

    record Tokens(String access, String refresh) {}
    record Channel(String id, String title) {}
    /** Exactly one is set: the finished video, or how many bytes YouTube already has. */
    record Progress(String videoId, long received) {}
    record Status(String privacy, String upload, String reason) {}
    record Upload(String title, String description, List<String> tags, boolean synthetic, Instant publishAt) {}

    private final ObjectMapper mapper;
    private final String clientId, clientSecret, redirect, api, oauth, consent;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).version(HttpClient.Version.HTTP_1_1).build();

    YouTubeClient(ObjectMapper mapper,
                  @Value("${mediaos.publishing.youtube.client-id:}") String clientId,
                  @Value("${mediaos.publishing.youtube.client-secret:}") String clientSecret,
                  @Value("${mediaos.publishing.public-url:http://localhost:8080}") String publicUrl,
                  @Value("${mediaos.publishing.youtube.api-url:https://www.googleapis.com}") String api,
                  @Value("${mediaos.publishing.youtube.oauth-url:https://oauth2.googleapis.com}") String oauth,
                  @Value("${mediaos.publishing.youtube.consent-url:https://accounts.google.com/o/oauth2/v2/auth}") String consent) {
        this.mapper = mapper;
        this.clientId = clientId.strip();
        this.clientSecret = clientSecret.strip();
        this.redirect = publicUrl.replaceAll("/+$", "") + "/api/v1/publishing/youtube/callback";
        this.api = api;
        this.oauth = oauth;
        this.consent = consent;
    }

    boolean configured() { return !clientId.isEmpty() && !clientSecret.isEmpty(); }

    String consentUrl(String state, String challenge) {
        var query = new LinkedHashMap<String, String>();
        query.put("client_id", clientId);
        query.put("redirect_uri", redirect);
        query.put("response_type", "code");
        query.put("scope", UPLOAD_SCOPE + " " + READ_SCOPE);
        query.put("access_type", "offline");
        query.put("prompt", "consent");
        query.put("state", state);
        query.put("code_challenge", challenge);
        query.put("code_challenge_method", "S256");
        return consent + "?" + form(query);
    }

    Tokens exchange(String code, String verifier) throws PublishingException {
        JsonNode token = token(Map.of("grant_type", "authorization_code", "code", code, "redirect_uri", redirect, "code_verifier", verifier));
        Set<String> granted = Set.of(token.path("scope").asText("").split(" "));
        if (!granted.containsAll(List.of(UPLOAD_SCOPE, READ_SCOPE)) || token.path("refresh_token").asText("").isEmpty())
            throw new PublishingException(Kind.REJECTED, "Google did not allow both YouTube permissions. Connect again and tick both.");
        return new Tokens(token.path("access_token").asText(), token.path("refresh_token").asText());
    }

    String refresh(String refreshToken) throws PublishingException {
        return token(Map.of("grant_type", "refresh_token", "refresh_token", refreshToken)).path("access_token").asText();
    }

    void revoke(String refreshToken) throws PublishingException {
        send(HttpRequest.newBuilder(URI.create(oauth + "/revoke")).timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(Map.of("token", refreshToken)))).build());
    }

    Channel channel(String access) throws PublishingException {
        JsonNode item = json(authorized("/youtube/v3/channels?part=snippet&mine=true", access).GET().build()).path("items").path(0);
        if (item.path("id").asText("").isEmpty())
            throw new PublishingException(Kind.REJECTED, "This Google account has no YouTube channel.");
        return new Channel(item.path("id").asText(), item.path("snippet").path("title").asText("YouTube channel"));
    }

    /** Opens an upload. Nothing exists on YouTube until all bytes arrive at the returned address. */
    String open(String access, Upload upload, long bytes) throws PublishingException {
        var status = Map.of("privacyStatus", "private", "publishAt", upload.publishAt().toString(),
                "selfDeclaredMadeForKids", false, "containsSyntheticMedia", upload.synthetic(), "embeddable", true);
        var snippet = Map.of("title", upload.title(), "description", upload.description(), "tags", upload.tags(),
                "categoryId", "28", "defaultLanguage", "en", "defaultAudioLanguage", "en");
        String body;
        try { body = mapper.writeValueAsString(Map.of("snippet", snippet, "status", status)); }
        catch (IOException e) { throw new PublishingException(Kind.REJECTED, "The Short could not be prepared."); }
        var response = send(authorized("/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status", access)
                .header("Content-Type", "application/json; charset=UTF-8").header("X-Upload-Content-Type", "video/mp4")
                .header("X-Upload-Content-Length", Long.toString(bytes)).POST(HttpRequest.BodyPublishers.ofString(body)).build());
        if (response.statusCode() != 200) throw failure(response);
        String session = response.headers().firstValue("Location").orElse("");
        if (!ours(session)) throw new PublishingException(Kind.RETRY, "YouTube did not open the upload.");
        return session;
    }

    Progress upload(String session, Path file, long from) throws PublishingException {
        requireOurs(session);
        try (InputStream input = Files.newInputStream(file)) {
            long size = Files.size(file);
            input.skipNBytes(from);
            var body = HttpRequest.BodyPublishers.fromPublisher(HttpRequest.BodyPublishers.ofInputStream(() -> input), size - from);
            return progress(send(HttpRequest.newBuilder(URI.create(session)).timeout(Duration.ofMinutes(15))
                    .header("Content-Type", "video/mp4").header("Content-Range", "bytes " + from + "-" + (size - 1) + "/" + size)
                    .PUT(body).build()));
        } catch (IOException e) { throw new PublishingException(Kind.RETRY, "The video file could not be read."); }
    }

    Progress query(String session) throws PublishingException {
        requireOurs(session);
        return progress(send(HttpRequest.newBuilder(URI.create(session)).timeout(Duration.ofSeconds(30))
                .header("Content-Range", "bytes */*").PUT(HttpRequest.BodyPublishers.noBody()).build()));
    }

    /** Null when YouTube no longer has the video. */
    Status status(String access, String videoId) throws PublishingException {
        JsonNode item = json(authorized("/youtube/v3/videos?part=status&id=" + encode(videoId), access).GET().build()).path("items").path(0);
        if (item.isMissingNode()) return null;
        JsonNode s = item.path("status");
        return new Status(s.path("privacyStatus").asText(""), s.path("uploadStatus").asText(""),
                s.path("rejectionReason").asText(s.path("failureReason").asText("")));
    }

    private Progress progress(HttpResponse<String> response) throws PublishingException {
        int status = response.statusCode();
        if (status == 308) {
            // No Range header means no byte is stored yet.
            String range = response.headers().firstValue("Range").orElse("");
            return new Progress(null, range.matches("bytes=0-\\d{1,12}") ? Long.parseLong(range.substring(8)) + 1 : 0);
        }
        if (status == 200 || status == 201) {
            String id = read(response).path("id").asText("");
            if (!id.matches("[A-Za-z0-9_-]{6,20}")) throw new PublishingException(Kind.UNKNOWN, "YouTube took the video but sent no address.");
            return new Progress(id, 0);
        }
        if (status == 404 || status == 410) throw new PublishingException(Kind.UNKNOWN, "YouTube closed the upload before confirming it.");
        throw failure(response);
    }

    private JsonNode token(Map<String, String> values) throws PublishingException {
        var all = new LinkedHashMap<>(values);
        all.put("client_id", clientId);
        all.put("client_secret", clientSecret);
        var response = send(HttpRequest.newBuilder(URI.create(oauth + "/token")).timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form(all))).build());
        if (response.statusCode() == 200) {
            JsonNode token = read(response);
            if (!token.path("access_token").asText("").isEmpty()) return token;
        }
        if (response.statusCode() >= 500 || response.statusCode() == 429) throw new PublishingException(Kind.RETRY, "Google sign-in is not answering.");
        if ("invalid_client".equals(read(response).path("error").asText()))
            throw new PublishingException(Kind.REJECTED, "Google did not accept the MediaOS client settings.");
        throw new PublishingException(Kind.REJECTED, RECONNECT);
    }

    private JsonNode json(HttpRequest request) throws PublishingException {
        var response = send(request);
        if (response.statusCode() != 200) throw failure(response);
        return read(response);
    }

    private PublishingException failure(HttpResponse<String> response) {
        int status = response.statusCode();
        String reason = "", message = "";
        try {
            JsonNode error = mapper.readTree(response.body()).path("error");
            reason = error.path("errors").path(0).path("reason").asText("");
            message = error.path("message").asText("").replaceAll("<[^>]*>", "");
        } catch (IOException ignored) { /* not JSON */ }
        if (status >= 500 || status == 429 || Set.of("quotaExceeded", "rateLimitExceeded", "userRateLimitExceeded").contains(reason))
            return new PublishingException(Kind.RETRY, "YouTube is busy or today's limit is used up.");
        if (status == 401) return new PublishingException(Kind.REJECTED, RECONNECT);
        if ("uploadLimitExceeded".equals(reason)) return new PublishingException(Kind.REJECTED, "The channel reached YouTube's upload limit for today.");
        if (message.length() > 200) message = message.substring(0, 200);
        return new PublishingException(Kind.REJECTED, "YouTube refused: " + (message.isBlank() ? "error " + status : message));
    }

    private HttpResponse<String> send(HttpRequest request) throws PublishingException {
        try { return http.send(request, HttpResponse.BodyHandlers.ofString()); }
        catch (IOException e) { throw new PublishingException(Kind.RETRY, "YouTube could not be reached."); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new PublishingException(Kind.RETRY, "Publishing was interrupted."); }
    }

    private JsonNode read(HttpResponse<String> response) throws PublishingException {
        try { return mapper.readTree(response.body()); }
        catch (IOException e) { throw new PublishingException(Kind.RETRY, "YouTube sent an unreadable answer."); }
    }

    private HttpRequest.Builder authorized(String path, String access) {
        return HttpRequest.newBuilder(URI.create(api + path)).timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + access);
    }

    private boolean ours(String session) { return session.startsWith(api + "/upload/youtube/v3/videos?"); }
    private void requireOurs(String session) { if (!ours(session)) throw new IllegalStateException("Unexpected upload address."); }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static String form(Map<String, String> values) {
        return values.entrySet().stream().map(e -> encode(e.getKey()) + "=" + encode(e.getValue())).collect(Collectors.joining("&"));
    }
}
