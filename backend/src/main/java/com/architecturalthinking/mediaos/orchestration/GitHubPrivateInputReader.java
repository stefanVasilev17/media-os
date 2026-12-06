package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/** Read-only GitHub transport for one configured private repository. No application wiring. */
public final class GitHubPrivateInputReader implements AgentDispatchAuthorization.PrivateInputReader {
    private static final String API = "https://api.github.com";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(8);
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;
    private final String repository;
    private final long repositoryId;
    private final JsonGet transport;

    public GitHubPrivateInputReader(String repository, long repositoryId, Supplier<String> credential,
            ObjectMapper mapper) {
        this(repository, repositoryId, authenticatedGet(credential, mapper));
    }

    @FunctionalInterface
    interface JsonGet {
        JsonNode get(String path) throws IOException;
    }

    GitHubPrivateInputReader(String repository, long repositoryId, JsonGet transport) {
        if (repository == null || !repository.matches("[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+")
                || repository.endsWith("/.") || repository.endsWith("/..") || repositoryId <= 0) {
            throw new IllegalArgumentException("Invalid GitHub repository configuration");
        }
        this.repository = repository;
        this.repositoryId = repositoryId;
        this.transport = Objects.requireNonNull(transport);
    }

    @Override
    public AgentDispatchAuthorization.ObservedInput read(AgentRequestIntent.PrivateInput expected) throws IOException {
        if (!repository.equals(expected.repository())) {
            throw new IOException("Private repository outside the configured scope");
        }
        String root = "/repos/" + repository;
        JsonNode metadata = transport.get(root);
        if (!repository.equals(metadata.path("full_name").asText())
                || !metadata.path("id").isIntegralNumber() || !metadata.path("id").canConvertToLong()
                || metadata.path("id").longValue() != repositoryId
                || !"private".equals(metadata.path("visibility").asText())
                || !metadata.path("private").isBoolean() || !metadata.path("private").booleanValue()) {
            throw new IOException("Unexpected GitHub repository identity or visibility");
        }
        JsonNode commit = transport.get(root + "/git/commits/" + expected.commit());
        if (!expected.commit().equals(sha(commit))) {
            throw new IOException("Unexpected GitHub commit identity");
        }
        String[] segments = expected.path().split("/");
        String parentTree = entry(root, sha(commit.path("tree")), segments[0], "tree", "040000");
        String blob = entry(root, parentTree, segments[1], "blob", "100644");
        if (!expected.blob().equals(blob)) {
            throw new IOException("Unexpected GitHub blob in pinned commit");
        }
        JsonNode object = transport.get(root + "/git/blobs/" + blob);
        JsonNode size = object.path("size");
        if (!blob.equals(sha(object)) || !"base64".equals(object.path("encoding").asText())
                || !object.path("content").isTextual() || !size.isIntegralNumber() || !size.canConvertToInt()
                || size.intValue() <= 0 || size.intValue() > AgentArtifactPin.MAX_BYTES) {
            throw new IOException("Unexpected GitHub blob metadata");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(object.path("content").textValue().replace("\n", "").replace("\r", ""));
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid GitHub blob encoding");
        }
        if (bytes.length != size.intValue()) {
            throw new IOException("GitHub blob size mismatch");
        }
        return new AgentDispatchAuthorization.ObservedInput(repository, true, expected.commit(), expected.path(), blob, bytes);
    }

    private String entry(String root, String treeId, String name, String type, String mode) throws IOException {
        JsonNode tree = transport.get(root + "/git/trees/" + treeId);
        JsonNode entries = tree.path("tree");
        if (!treeId.equals(sha(tree)) || !entries.isArray() || !tree.path("truncated").isBoolean()
                || tree.path("truncated").booleanValue()) {
            throw new IOException("Incomplete GitHub tree evidence");
        }
        String id = null;
        for (JsonNode candidate : entries) {
            if (name.equals(candidate.path("path").asText())) {
                if (id != null || !type.equals(candidate.path("type").asText()) || !mode.equals(candidate.path("mode").asText())) {
                    throw new IOException("Unexpected GitHub tree entry");
                }
                id = sha(candidate);
            }
        }
        if (id == null) {
            throw new IOException("Missing GitHub tree entry");
        }
        return id;
    }

    private static String sha(JsonNode node) throws IOException {
        String value = node.path("sha").asText();
        if (!value.matches("[0-9a-f]{40}")) {
            throw new IOException("Invalid GitHub object identity");
        }
        return value;
    }

    private static JsonGet authenticatedGet(Supplier<String> credential, ObjectMapper mapper) {
        Objects.requireNonNull(credential);
        var json = mapper.reader().with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        return path -> {
            String token = credential.get();
            if (token == null || !token.matches("[A-Za-z0-9_]{1,2048}")) {
                throw new IOException("Private GitHub read credential unavailable");
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create(API + path)).timeout(REQUEST_TIMEOUT)
                    .header("Accept", "application/vnd.github+json").header("X-GitHub-Api-Version", "2022-11-28")
                    .header("Authorization", "Bearer " + token).GET().build();
            var pending = client.sendAsync(request, ignored -> boundedBody());
            try {
                HttpResponse<byte[]> response = pending.get(REQUEST_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
                if (response.statusCode() != 200) {
                    throw new IOException("Private GitHub read failed with HTTP " + response.statusCode());
                }
                JsonNode document = json.readTree(response.body());
                if (document == null || !document.isObject()) {
                    throw new IOException("Unexpected private GitHub JSON response");
                }
                return document;
            } catch (InterruptedException interrupted) {
                pending.cancel(true);
                Thread.currentThread().interrupt();
                throw new IOException("Private GitHub read interrupted");
            } catch (TimeoutException timeout) {
                pending.cancel(true);
                throw new IOException("Private GitHub read timed out");
            } catch (ExecutionException unavailable) {
                throw new IOException("Private GitHub response unavailable or exceeds the size limit");
            } catch (JsonProcessingException invalid) {
                throw new IOException("Invalid private GitHub JSON response");
            }
        };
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
