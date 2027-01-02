package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MediaObjectStoreVideoContentTest {
    private static final String KEY = MediaObjectStore.videoKey(UUID.randomUUID());
    private final byte[] film = new byte[200_000];

    @Test
    void acceptsTheExactStoredFilm() {
        Arrays.fill(film, (byte) 7);
        assertDoesNotThrow(() -> storeServing(film).verifyVideoContent(KEY, MediaObjectStore.sha256(film), film.length));
    }

    @Test
    void refusesChangedOrShortenedContentEvenWhenTheMetadataStillMatches() {
        byte[] changed = film.clone();
        changed[150_000] = 1;
        assertConflict(changed);
        assertConflict(Arrays.copyOf(film, film.length - 1));
    }

    private void assertConflict(byte[] served) {
        var refusal = assertThrows(ResponseStatusException.class,
                () -> storeServing(served).verifyVideoContent(KEY, MediaObjectStore.sha256(film), film.length));
        assertEquals(409, refusal.getStatusCode().value());
    }

    private MediaObjectStore storeServing(byte[] served) {
        S3Client client = mock(S3Client.class);
        when(client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder()
                .contentLength((long) film.length)
                .metadata(Map.of("sha256", MediaObjectStore.sha256(film), "owner", "mediaos-video")).build());
        when(client.getObject(any(GetObjectRequest.class))).thenReturn(
                new ResponseInputStream<>(GetObjectResponse.builder().build(), new ByteArrayInputStream(served)));
        MediaObjectStore store = new MediaObjectStore(false, false, "", "bucket", "", "", "");
        ReflectionTestUtils.setField(store, "client", client);
        return store;
    }
}
