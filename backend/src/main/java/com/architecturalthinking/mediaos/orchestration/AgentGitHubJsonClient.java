package com.architecturalthinking.mediaos.orchestration;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** Bounded JSON I/O for the agent adapters. Every caller constructs paths from trusted scopes. */
final class AgentGitHubJsonClient {
    private static final String API = "https://api.github.com";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;
    private static final Pattern NEXT_PAGE = Pattern.compile(";\\s*rel=\"next\"(?:\\s*[,;]|\\s*$)");
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final Supplier<String> credential;
    private final ObjectReader json;

    AgentGitHubJsonClient(Supplier<String> credential, ObjectMapper mapper) {
        this.credential = Objects.requireNonNull(credential);
        json = mapper.reader().with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    JsonNode get(String path) throws IOException {
        return page(path).body();
    }

    JsonNode post(String path, JsonNode body) throws IOException {
        return request(path, Objects.requireNonNull(body)).body();
    }

    record Page(JsonNode body, boolean hasNext) {}

    Page page(String path) throws IOException {
        return request(path, null);
    }

    private Page request(String path, JsonNode body) throws IOException {
        String token = credential.get();
        if (token == null || !token.matches("[A-Za-z0-9_]{1,2048}")) {
            throw new IOException("Scoped GitHub credential unavailable");
        }
        var request = HttpRequest.newBuilder(URI.create(API + path)).timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/vnd.github+json").header("X-GitHub-Api-Version", "2022-11-28")
                .header("Authorization", "Bearer " + token);
        if (body != null) {
            request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        }
        var pending = client.sendAsync(request.build(), ignored -> boundedBody());
        try {
            HttpResponse<byte[]> response = pending.get(REQUEST_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            if (response.statusCode() != (body == null ? 200 : 201)) {
                throw new IOException("Scoped GitHub request failed with HTTP " + response.statusCode());
            }
            JsonNode document = json.readTree(response.body());
            if (document == null || !document.isContainerNode()) {
                throw new IOException("Unexpected GitHub JSON response");
            }
            boolean hasNext = response.headers().allValues("Link").stream()
                    .anyMatch(link -> NEXT_PAGE.matcher(link).find());
            return new Page(document, hasNext);
        } catch (InterruptedException interrupted) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new IOException("Scoped GitHub request interrupted");
        } catch (TimeoutException timeout) {
            pending.cancel(true);
            throw new IOException("Scoped GitHub request timed out");
        } catch (ExecutionException unavailable) {
            throw new IOException("Scoped GitHub response unavailable or exceeds the size limit");
        } catch (JsonProcessingException invalid) {
            throw new IOException("Invalid GitHub JSON response");
        }
    }

    static HttpResponse.BodySubscriber<byte[]> boundedBody() {
        var delegate = HttpResponse.BodySubscribers.ofByteArray();
        return new HttpResponse.BodySubscriber<>() {
            private Flow.Subscription subscription;
            private long received;

            @Override
            public CompletionStage<byte[]> getBody() {
                return delegate.getBody();
            }

            @Override
            public void onSubscribe(Flow.Subscription value) {
                subscription = value;
                delegate.onSubscribe(value);
            }

            @Override
            public void onNext(List<ByteBuffer> buffers) {
                for (ByteBuffer buffer : buffers) {
                    received += buffer.remaining();
                }
                if (received > MAX_RESPONSE_BYTES) {
                    subscription.cancel();
                    delegate.onError(new IOException("GitHub response exceeds the size limit"));
                    return;
                }
                delegate.onNext(buffers);
            }

            @Override public void onError(Throwable error) { delegate.onError(error); }
            @Override public void onComplete() { delegate.onComplete(); }
        };
    }
}
