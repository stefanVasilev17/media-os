package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentResultChainFixture;
import com.architecturalthinking.mediaos.concept.AgentResultContract;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.util.*;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentCorrectionHistoryControllerTest {
    private static final String PIN = "a".repeat(40);
    private static final String PRIVATE = "example/private";
    private final UUID batch = UUID.randomUUID();
    private final AgentDispatchService service = mock(AgentDispatchService.class);
    private final AgentCorrectionHistoryController controller = new AgentCorrectionHistoryController(service);

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test
    void endpointRemainsDisabledWithoutNewFlag() {
        new ApplicationContextRunner().withUserConfiguration(AgentCorrectionHistoryController.class)
                .withPropertyValues("mediaos.agent-dispatch.enabled=true", "mediaos.agent-result.enabled=true",
                        "mediaos.worker-auth.enabled=true", "mediaos.concept-studio.enabled=true")
                .run(ctx -> {
                    assertNull(ctx.getStartupFailure());
                    assertTrue(ctx.getBeansOfType(AgentCorrectionHistoryController.class).isEmpty());
                });
    }

    @Test
    void nonDirectorCannotReadAnyEvidence() {
        authenticate("ROLE_VIEWER");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.history(batch)).getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void incompleteChainFailsBeforePrivateReads() throws Exception {
        authenticate("ROLE_DIRECTOR");
        when(service.list(batch)).thenReturn(List.of());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.history(batch)).getStatusCode());
        verify(service, never()).readResult(any(), any());
    }

    @Test
    void currentPinnedChainProducesAdvisoryHistoryWithNoStore() throws Exception {
        var rows = chain();
        var response = controller.history(batch);
        assertEquals("no-store", response.getHeaders().getCacheControl());
        var view = response.getBody();
        assertNotNull(view);
        assertEquals(batch, view.batchId());
        assertEquals(4, view.artifacts().size());
        assertEquals("F-1", view.entries().getFirst().finding().id());
        assertEquals("CHANGED", view.entries().getFirst().correction().disposition());
        assertEquals("RESOLVED", view.entries().getFirst().reevaluation().status());
        assertEquals("REFINE", view.entries().getFirst().learningReview().recommendation());
        assertEquals("REVISION_REQUIRED", view.recommendation());
        assertEquals("NOT_APPROVED", view.globalLearningStatus());
        assertTrue(view.advisoryOnly());
        for (var row : rows) verify(service).readResult(batch, row.prepared().snapshot().task().plan().requestId());
    }

    @Test
    void conflictingArtifactAndChangedSnapshotFailClosed() throws Exception {
        var rows = chain();
        var id = rows.getFirst().prepared().snapshot().task().plan().requestId();
        when(service.hasResultConflict(id)).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.history(batch)).getStatusCode());
        verify(service, never()).readResult(any(), any());
        when(service.hasResultConflict(id)).thenReturn(false);
        when(service.list(batch)).thenReturn(rows, List.of());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.history(batch)).getStatusCode());
    }

    @Test
    void tamperedOrUnavailablePrivateBytesCannotBeProjected() throws Exception {
        var rows = chain();
        UUID id = rows.getFirst().prepared().snapshot().task().plan().requestId();
        when(service.readResult(batch, id)).thenReturn(new byte[]{1,2,3});
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.history(batch)).getStatusCode());
        when(service.readResult(batch, id)).thenThrow(new IOException("synthetic unavailable"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, assertThrows(ResponseStatusException.class,
                () -> controller.history(batch)).getStatusCode());
    }

    private List<AgentTaskLedger.Authorized> chain() throws Exception {
        authenticate("ROLE_DIRECTOR");
        String actor = DirectorIdentity.requireDirector().auditName();
        List<String> ids = java.util.stream.IntStream.range(0,4).mapToObj(i -> UUID.randomUUID().toString()).toList();
        var chain = AgentResultChainFixture.build(new AgentResultContract.PolicyPins(PIN, PIN, PIN), ids,
                PRIVATE, List.of("b".repeat(40),"c".repeat(40),"d".repeat(40),"e".repeat(40)), 0, n -> {});
        var inputs = List.of(chain.original(), chain.review(), chain.revision(), chain.reevaluation());
        var scope = new AgentTaskLedger.ResultScope(123, PIN);
        var rows = new ArrayList<AgentTaskLedger.Authorized>();
        AgentRequestIntent.PrivateInput previous = null;
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        for (int i = 0; i < 4; i++) {
            var input = inputs.get(i);
            UUID id = UUID.fromString(input.requestId());
            var operation = Operation.values()[i];
            String digest = input.pin().verify(input.bytes());
            var manifest = new AgentRequestIntent.PrivateInput(PRIVATE, "f".repeat(40),
                    "requests/" + id + ".json", "f".repeat(40), "f".repeat(64));
            var source = previous == null ? manifest : previous;
            var target = new Target(PRIVATE, "result/" + id, input.pin().path());
            var plan = new Plan(id, batch, operation, 1, source.sha256(), PIN, PIN, PIN, target, now.plusSeconds(600));
            var artifact = new Result(id, operation, 1, 2, target, input.pin().commit(), input.pin().blob(), digest);
            var task = new Task(plan, Status.CONTRACT_VALIDATED, 5, 2, now, null, artifact, null);
            var intent = new AgentRequestIntent(id, operation, source, "example/public", PIN);
            var prepared = new AgentTaskLedger.Prepared(new AgentTaskLedger.Snapshot(task, actor), intent);
            rows.add(new AgentTaskLedger.Authorized(prepared, scope, UUID.randomUUID(), manifest));
            when(service.readResult(batch, id)).thenReturn(input.bytes());
            previous = new AgentRequestIntent.PrivateInput(PRIVATE, artifact.commit(), target.path(), artifact.blob(), digest);
        }
        when(service.list(batch)).thenReturn(List.copyOf(rows));
        return rows;
    }

    private static void authenticate(String role) {
        var jwt = Jwt.withTokenValue("fixture").header("alg","RS256")
                .issuer("https://example.test").subject("ci-actor").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(role))));
    }
}
