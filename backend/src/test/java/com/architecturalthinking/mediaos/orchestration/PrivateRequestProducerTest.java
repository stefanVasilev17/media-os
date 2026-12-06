package com.architecturalthinking.mediaos.orchestration;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PrivateRequestProducerTest {
    private static final UUID ID = UUID.randomUUID();
    private static final byte[] BYTES = "{\"synthetic\":true}".getBytes(StandardCharsets.UTF_8);
    private static final AgentRequestIntent.PrivateInput PIN = new AgentRequestIntent.PrivateInput(
            "example/private", "a".repeat(40), "requests/" + ID + ".json", "b".repeat(40), "c".repeat(64));

    private static final class Port implements PrivateRequestProducer.Port {
        GitHubPrivateInputReader.StagedRequest value;
        int reads, writes;
        boolean loseResponse, unavailable, failBeforeCreate;
        @Override public Optional<GitHubPrivateInputReader.StagedRequest> find(UUID request) throws IOException {
            assertEquals(ID, request); reads++;
            if (unavailable) throw new IOException("Synthetic lookup failure");
            return Optional.ofNullable(value);
        }
        @Override public void create(UUID request, byte[] bytes) throws IOException {
            assertEquals(ID, request); writes++;
            if (failBeforeCreate) throw new IOException("Synthetic failure");
            value = new GitHubPrivateInputReader.StagedRequest(PIN, bytes);
            if (loseResponse) throw new IOException("Synthetic lost response");
        }
    }

    @Test void exactReplayAndLostResponseNeverCreateTwice() throws Exception {
        var port = new Port(); port.loseResponse = true;
        var producer = new PrivateRequestProducer(port);
        assertEquals(PIN, producer.stage(ID, BYTES).pin());
        assertEquals(PIN, producer.stage(ID, BYTES).pin());
        assertEquals(1, port.writes);
        assertEquals(3, port.reads);
        assertThrows(AgentTaskLedger.Conflict.class, () -> producer.stage(ID, new byte[]{1}));
        assertEquals(1, port.writes);
    }

    @Test void incompleteReadAndUnconfirmedWriteFailClosed() {
        var port = new Port(); port.unavailable = true;
        var producer = new PrivateRequestProducer(port);
        assertThrows(IOException.class, () -> producer.stage(ID, BYTES));
        assertEquals(0, port.writes);
        port.unavailable = false; port.failBeforeCreate = true;
        assertThrows(IOException.class, () -> producer.stage(ID, BYTES));
        assertEquals(1, port.writes);
        assertNull(port.value);
    }
}
