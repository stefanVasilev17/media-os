package com.architecturalthinking.mediaos.publishing;

import com.architecturalthinking.mediaos.publishing.PublishingException.Kind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** DEV Community (Forem API v1). The key comes only from the environment. */
@Component
class DevClient {
    record Article(String id, String url, boolean published) {}

    private final ObjectMapper mapper;
    private final String base;
    private final String key;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    DevClient(ObjectMapper mapper, @Value("${mediaos.publishing.dev.base-url:https://dev.to}") String base,
              @Value("${mediaos.publishing.dev.api-key:}") String key) {
        this.mapper = mapper;
        this.base = base;
        this.key = key.strip();
    }

    boolean configured() { return !key.isEmpty(); }

    /** The account this key belongs to. */
    String username() throws PublishingException {
        return read(send(request("/api/users/me").GET().build(), false)).path("username").asText("");
    }

    Article publish(String title, String body, String description, List<String> tags) throws PublishingException {
        var article = new java.util.LinkedHashMap<String, Object>(Map.of("title", title, "body_markdown", body, "published", true, "tags", tags));
        if (!description.isBlank()) article.put("description", description);
        String json;
        try { json = mapper.writeValueAsString(Map.of("article", article)); }
        catch (IOException e) { throw new PublishingException(Kind.REJECTED, "The article could not be prepared."); }
        JsonNode created = read(send(request("/api/articles").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), true));
        Article result = article(created);
        if (result == null) throw new PublishingException(Kind.UNKNOWN, "DEV answered without an article address.");
        return result;
    }

    /** An article with exactly this title on the connected account, live ones first. */
    Optional<Article> findByTitle(String title) throws PublishingException {
        Article draft = null;
        for (int page = 1; page <= 10; page++) {
            JsonNode list = read(send(request("/api/articles/me/all?per_page=100&page=" + page).GET().build(), false));
            if (!list.isArray()) throw new PublishingException(Kind.RETRY, "DEV did not return the article list.");
            for (JsonNode node : list) {
                if (!title.equals(node.path("title").asText().strip())) continue;
                Article found = article(node);
                if (found != null && found.published()) return Optional.of(found);
                if (draft == null) draft = found;
            }
            if (list.size() < 100) break;
        }
        return Optional.ofNullable(draft);
    }

    private static Article article(JsonNode node) {
        String url = node.path("url").asText("");
        if (!node.path("id").canConvertToLong() || url.isEmpty()) return null;
        return new Article(node.path("id").asText(), url, node.path("published").asBoolean(node.hasNonNull("published_at")));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(40)).header("api-key", key)
                .header("Accept", "application/vnd.forem.api-v1+json").header("User-Agent", "MediaOS");
    }

    private HttpResponse<String> send(HttpRequest request, boolean creates) throws PublishingException {
        HttpResponse<String> response;
        try { response = http.send(request, HttpResponse.BodyHandlers.ofString()); }
        catch (ConnectException | HttpConnectTimeoutException e) { throw new PublishingException(Kind.RETRY, "DEV could not be reached."); }
        catch (IOException e) { throw new PublishingException(creates ? Kind.UNKNOWN : Kind.RETRY, "DEV stopped answering."); }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new PublishingException(creates ? Kind.UNKNOWN : Kind.RETRY, "Publishing was interrupted.");
        }
        int status = response.statusCode();
        if (status / 100 == 2) return response;
        if (status == 401 || status == 403) throw new PublishingException(Kind.REJECTED, "DEV did not accept the API key.");
        if (status == 429) throw new PublishingException(Kind.RETRY, "DEV asked MediaOS to slow down.");
        if (status >= 500) throw new PublishingException(creates ? Kind.UNKNOWN : Kind.RETRY, "DEV had a server error (" + status + ").");
        throw new PublishingException(Kind.REJECTED, "DEV refused the article: " + reason(response.body(), status));
    }

    private String reason(String body, int status) {
        try {
            String text = mapper.readTree(body).path("error").asText("");
            if (!text.isBlank()) return text.length() > 200 ? text.substring(0, 200) : text;
        } catch (IOException ignored) { /* not JSON */ }
        return "error " + status;
    }

    private JsonNode read(HttpResponse<String> response) throws PublishingException {
        try { return mapper.readTree(response.body()); }
        catch (IOException e) {
            throw new PublishingException("POST".equals(response.request().method()) ? Kind.UNKNOWN : Kind.RETRY, "DEV sent an unreadable answer.");
        }
    }
}
