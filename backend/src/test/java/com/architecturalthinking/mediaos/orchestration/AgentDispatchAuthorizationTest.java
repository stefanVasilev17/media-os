package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.AgentResultContract.PolicyPins;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.architecturalthinking.mediaos.orchestration.AgentTaskStateMachine.*;
import static org.junit.jupiter.api.Assertions.*;

class AgentDispatchAuthorizationTest {
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final String KNOWLEDGE = "1".repeat(40);
    private static final String CONTRACT = "2".repeat(40);
    private static final String PACK = "3".repeat(40);
    private static final String INPUT_COMMIT = "4".repeat(40);
    private static final byte[] BYTES = "{\"fixture\":true}\n".getBytes(StandardCharsets.UTF_8);
    private final AgentDispatchAuthorization.Scope scope = new AgentDispatchAuthorization.Scope(
            "example/private", "example/public", Set.of(Operation.GENERATE_CONCEPTS),
            new PolicyPins(KNOWLEDGE, CONTRACT, PACK));

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void checksEnablementAndDirectorRoleBeforeReadingPrivateInput() throws Exception {
        var fixture = prepared(Operation.GENERATE_CONCEPTS, PACK);
        AgentDispatchAuthorization.PrivateInputReader unread = input -> fail("Unexpected private read");
        var enabled = authorizer(true, unread, Clock.fixed(NOW, ZoneOffset.UTC));
        assertThrows(ResponseStatusException.class, () -> enabled.authorize(fixture, NOW.plusSeconds(5)));
        authenticate("ROLE_VIEWER");
        assertThrows(ResponseStatusException.class, () -> enabled.authorize(fixture, NOW.plusSeconds(5)));
        authenticate("ROLE_DIRECTOR");
        var disabled = authorizer(false, unread, Clock.fixed(NOW, ZoneOffset.UTC));
        assertThrows(AgentTaskLedger.Conflict.class, () -> disabled.authorize(fixture, NOW.plusSeconds(5)));
    }

    @Test
    void bindsVerifiedDirectorAndExactClaimAndIntent() throws Exception {
        authenticate("ROLE_DIRECTOR");
        var fixture = prepared(Operation.GENERATE_CONCEPTS, PACK);
        var other = prepared(Operation.GENERATE_CONCEPTS, PACK);
        var calls = new AtomicInteger();
        var authorizer = authorizer(true, input -> {
            calls.incrementAndGet();
            return observed(input, true, input.commit(), BYTES);
        }, Clock.fixed(NOW, ZoneOffset.UTC));
        var actor = DirectorIdentity.requireDirector();
        var authority = authorizer.authorize(fixture, NOW.plusSeconds(5));
        SecurityContextHolder.clearContext();
        assertNull(authority.verify(other.snapshot().task(), other.intent()));
        assertNull(authority.verify(fixture.snapshot().task(), other.intent()));
        assertNull(authority.verify(uncertain(fixture.snapshot().task(), 2, 2, NOW, Failure.DISPATCH_UNCERTAIN),
                fixture.intent()));
        assertEquals(0, calls.get());
        var grant = authority.verify(fixture.snapshot().task(), fixture.intent());
        assertEquals(actor.auditName(), grant.actor());
        assertEquals(fixture.snapshot().task(), grant.claim());
        assertEquals(fixture.intent(), grant.intent());
        assertEquals(NOW.plusSeconds(5), grant.expiresAt());
        assertEquals(grant.id(), authority.verify(fixture.snapshot().task(), fixture.intent()).id());
    }

    @Test
    void rejectsDeniedOperationMismatchedPinsAndExpiryOutsideLease() throws Exception {
        authenticate("ROLE_DIRECTOR");
        var authorizer = authorizer(true, input -> fail("Unexpected private read"), Clock.fixed(NOW, ZoneOffset.UTC));
        var wrongOperation = prepared(Operation.REVIEW_CONCEPTS, PACK);
        var wrongPin = prepared(Operation.GENERATE_CONCEPTS, CONTRACT);
        var valid = prepared(Operation.GENERATE_CONCEPTS, PACK);
        assertThrows(AgentTaskLedger.Conflict.class, () -> authorizer.authorize(wrongOperation, NOW.plusSeconds(5)));
        assertThrows(AgentTaskLedger.Conflict.class, () -> authorizer.authorize(wrongPin, NOW.plusSeconds(5)));
        assertThrows(AgentTaskLedger.Conflict.class, () -> authorizer.authorize(valid, NOW));
        assertThrows(AgentTaskLedger.Conflict.class, () -> authorizer.authorize(valid, NOW.plusSeconds(31)));
    }

    @Test
    void rejectsPublicWrongCommitTamperedAndUnavailablePrivateInputs() throws Exception {
        authenticate("ROLE_DIRECTOR");
        var prepared = prepared(Operation.GENERATE_CONCEPTS, PACK);
        var pin = prepared.intent().input();
        for (var artifact : List.of(observed(pin, false, pin.commit(), BYTES),
                observed(pin, true, PACK, BYTES),
                observed(pin, true, pin.commit(), new byte[]{1, 2, 3}))) {
            var authority = authorizer(true, input -> artifact, Clock.fixed(NOW, ZoneOffset.UTC))
                    .authorize(prepared, NOW.plusSeconds(5));
            assertNull(authority.verify(prepared.snapshot().task(), prepared.intent()));
        }
        var missing = authorizer(true, input -> {
            throw new IOException("Synthetic read failure");
        }, Clock.fixed(NOW, ZoneOffset.UTC)).authorize(prepared, NOW.plusSeconds(5));
        assertThrows(IOException.class, () -> missing.verify(prepared.snapshot().task(), prepared.intent()));
    }

    @Test
    void checksExpiryAgainAfterPrivateRead() throws Exception {
        authenticate("ROLE_DIRECTOR");
        var prepared = prepared(Operation.GENERATE_CONCEPTS, PACK);
        var clock = new Clock() {
            private Instant current = NOW;
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { throw new UnsupportedOperationException(); }
            @Override public Instant instant() { return current; }
            void advance() { current = NOW.plusSeconds(5); }
        };
        var authority = authorizer(true, input -> {
            clock.advance();
            return observed(input, true, input.commit(), BYTES);
        }, clock).authorize(prepared, NOW.plusSeconds(5));
        assertNull(authority.verify(prepared.snapshot().task(), prepared.intent()));
    }

    private AgentDispatchAuthorization authorizer(boolean enabled, AgentDispatchAuthorization.PrivateInputReader reader,
            Clock clock) {
        return new AgentDispatchAuthorization(enabled, scope, reader, clock);
    }

    private static AgentDispatchAuthorization.ObservedInput observed(AgentRequestIntent.PrivateInput input,
            boolean privateRepository, String commit, byte[] bytes) {
        return new AgentDispatchAuthorization.ObservedInput(input.repository(), privateRepository, commit,
                input.path(), input.blob(), bytes);
    }

    private static AgentTaskLedger.Prepared prepared(Operation operation, String pack) throws Exception {
        UUID id = UUID.randomUUID();
        String sha256 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(BYTES));
        var hash = MessageDigest.getInstance("SHA-1");
        hash.update(("blob " + BYTES.length + "\0").getBytes(StandardCharsets.US_ASCII));
        String blob = HexFormat.of().formatHex(hash.digest(BYTES));
        var plan = new Plan(id, UUID.randomUUID(), operation, 1, sha256, KNOWLEDGE, CONTRACT,
                pack, new Target("example/private", "test/synthetic", "results/" + id + ".json"),
                NOW.plusSeconds(60));
        var task = claimDispatch(preflightPassed(receive(plan, NOW), 0, NOW), 1, NOW, Duration.ofSeconds(30));
        var intent = new AgentRequestIntent(id, operation,
                new AgentRequestIntent.PrivateInput("example/private", INPUT_COMMIT, "requests/" + id + ".json",
                        blob, sha256), "example/public", KNOWLEDGE);
        return new AgentTaskLedger.Prepared(new AgentTaskLedger.Snapshot(task, "creator"), intent);
    }

    private static void authenticate(String role) {
        var jwt = Jwt.withTokenValue("fixture").header("alg", "RS256")
                .issuer("https://example.test").subject("ci-actor").build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(role))));
    }
}
