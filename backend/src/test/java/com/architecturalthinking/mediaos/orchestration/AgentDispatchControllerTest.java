package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentArtifactPin;
import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgentDispatchControllerTest {
    private static final String PIN = "a".repeat(40);
    private static final String PRIVATE = "example/private", PUBLIC = "example/public";
    private static final AgentDispatchSettings SETTINGS = new AgentDispatchSettings(
            PRIVATE, 123, PIN, PUBLIC, 456, PIN, new PolicyPins(PIN, PIN, PIN));
    private static final byte[] BYTES = "{\"synthetic\":true}".getBytes(StandardCharsets.UTF_8);

    @AfterEach
    void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test
    void dispatchRemainsOffUnlessAllThreeFlagsAreEnabled() {
        var runner = new ApplicationContextRunner().withUserConfiguration(
                AgentDispatchRuntimeConfiguration.class, AgentDispatchController.class);
        runner.run(context -> {
            assertNull(context.getStartupFailure());
            assertTrue(context.getBeansOfType(AgentDispatchWorker.class).isEmpty());
            assertTrue(context.getBeansOfType(AgentDispatchController.class).isEmpty());
        });
        runner.withPropertyValues("mediaos.agent-dispatch.enabled=true", "mediaos.agent-result.enabled=true")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertTrue(context.getBeansOfType(AgentDispatchWorker.class).isEmpty());
                    assertTrue(context.getBeansOfType(AgentDispatchController.class).isEmpty());
                });
    }

    @Test
    void controllerRequiresExplicitConfirmationAndPassedAuditedPreflight() {
        var service = mock(AgentDispatchService.class);
        var controller = new AgentDispatchController(service);
        var http = new MockHttpServletRequest();
        UUID batch = UUID.randomUUID(), request = UUID.randomUUID();
        var no = new AgentDispatchController.DispatchInput(request, Operation.GENERATE_CONCEPTS, false);
        var yes = new AgentDispatchController.DispatchInput(request, Operation.GENERATE_CONCEPTS, true);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> controller.prepare(batch, no, http)).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.prepare(batch, yes, http)).getStatusCode());
        http.setAttribute("MEDIA_OS_CREATION_PREFLIGHT", Map.of("passed", false, "auditId", UUID.randomUUID()));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> controller.prepare(batch, yes, http)).getStatusCode());
        verifyNoInteractions(service);
    }

    @Test
    void serviceRequiresVerifiedDirectorBeforeAnyLedgerOrPrivateRead() {
        var ledger = mock(AgentTaskLedger.class);
        var reader = mock(GitHubPrivateInputReader.class);
        var service = new AgentDispatchService(ledger, reader, SETTINGS, Clock.systemUTC(), new com.fasterxml.jackson.databind.ObjectMapper());
        UUID batch = UUID.randomUUID(), request = UUID.randomUUID();
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.prepare(batch, request, Operation.GENERATE_CONCEPTS, UUID.randomUUID())).getStatusCode());
        authenticate("ROLE_VIEWER");
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.read(batch, request)).getStatusCode());
        verifyNoInteractions(ledger, reader);
    }

    @Test
    void resultReviewUsesPinnedBytesAndRejectsConflictingOrTamperedEvidence() throws Exception {
        authenticate("ROLE_DIRECTOR");
        var ledger = mock(AgentTaskLedger.class);
        var reader = mock(GitHubPrivateInputReader.class);
        var service = new AgentDispatchService(ledger, reader, SETTINGS, Clock.systemUTC(), new com.fasterxml.jackson.databind.ObjectMapper());
        var authorized = validated();
        var task = authorized.prepared().snapshot().task();
        UUID id = task.plan().requestId(), batch = task.plan().batchId();
        var result = task.result();
        var pin = new AgentArtifactPin(PRIVATE, result.commit(), result.target().path(), result.blob());
        when(ledger.findAuthorized(id)).thenReturn(Optional.of(authorized));
        when(reader.readPrior(pin, 123)).thenReturn(new AgentResultProcessor.Artifact(pin, BYTES));
        var controller = new AgentDispatchController(service);
        var response = controller.result(batch, id);
        assertArrayEquals(BYTES, response.getBody());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertTrue(controller.get(batch, id).contractValidated());
        when(ledger.hasResultConflict(id)).thenReturn(true);
        assertTrue(controller.get(batch, id).resultConflict());
        assertFalse(controller.get(batch, id).contractValidated());
        assertThrows(AgentTaskLedger.Conflict.class, () -> service.readResult(batch, id));
        when(ledger.hasResultConflict(id)).thenReturn(false);
        when(reader.readPrior(pin, 123)).thenReturn(new AgentResultProcessor.Artifact(pin, new byte[]{1, 2, 3}));
        assertThrows(AgentTaskLedger.Conflict.class, () -> service.readResult(batch, id));
        assertThrows(AgentTaskLedger.Conflict.class, () -> service.readResult(UUID.randomUUID(), id));
    }

    private static AgentTaskLedger.Authorized validated() throws Exception {
        UUID id = UUID.randomUUID();
        var sha = MessageDigest.getInstance("SHA-1");
        sha.update(("blob " + BYTES.length + "\0").getBytes(StandardCharsets.US_ASCII));
        String blob = HexFormat.of().formatHex(sha.digest(BYTES));
        String digest = AgentArtifactPin.verifyGitBlob(blob, BYTES);
        Instant now = Instant.now();
        var input = new AgentRequestIntent.PrivateInput(PRIVATE, "b".repeat(40), "requests/" + id + ".json", blob, digest);
        var plan = new Plan(id, UUID.randomUUID(), Operation.GENERATE_CONCEPTS, 1, digest,
                PIN, PIN, PIN, new Target(PRIVATE, "result/" + id, "results/" + id + ".json"), now.plusSeconds(600));
        var claim = claimDispatch(preflightPassed(receive(plan, now), 0, now), 1, now, Duration.ofMinutes(2));
        var delivered = dispatched(claim, 2, 2, now);
        var received = receiveResult(delivered, 3, now,
                new Result(id, plan.operation(), 1, 2, plan.target(), PIN, blob, digest));
        var accepted = contractValidated(received, 4, now, digest);
        var intent = new AgentRequestIntent(id, plan.operation(), input, PUBLIC, PIN);
        var prepared = new AgentTaskLedger.Prepared(new AgentTaskLedger.Snapshot(accepted,
                DirectorIdentity.requireDirector().auditName()), intent);
        return new AgentTaskLedger.Authorized(prepared, SETTINGS.resultScope(), UUID.randomUUID(), input);
    }

    private static void authenticate(String role) {
        var jwt = Jwt.withTokenValue("fixture").header("alg", "RS256")
                .issuer("https://example.test").subject("ci-actor").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(role))));
    }
}
