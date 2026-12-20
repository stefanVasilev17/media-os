package com.architecturalthinking.mediaos.system;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class PreviewAuthorizationService {

    private static final int TTL_MINUTES = 5;

    private final JdbcClient jdbc;

    public PreviewAuthorizationService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record IssuedAuthorization(UUID token, OffsetDateTime expiresAt) {}

    @Transactional
    public IssuedAuthorization issue(String operation, String payload) {
        return issue(UUID.randomUUID(), operation, payload);
    }

    /** The server-generated approval identity is part of the parent planning estimate. */
    @Transactional
    public IssuedAuthorization issueParentPlanning(java.util.function.Function<UUID, String> boundPayload) {
        UUID token = UUID.randomUUID();
        return issue(token, "AUTONOMOUS_PARENT_PLANNING", boundPayload.apply(token));
    }

    private IssuedAuthorization issue(UUID token, String operation, String payload) {
        DirectorIdentity.Actor actor = DirectorIdentity.requireDirector();
        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(TTL_MINUTES);
        jdbc.sql("""
                insert into ai_preview_authorization(
                    id, operation, payload_hash, status, expires_at, actor_issuer, actor_subject)
                values (:id, :operation, :payloadHash, 'READY', :expiresAt, :actorIssuer, :actorSubject)
                """)
                .param("id", token)
                .param("operation", normalizeOperation(operation))
                .param("payloadHash", hash(payload))
                .param("expiresAt", expiresAt)
                .param("actorIssuer", actor.issuer())
                .param("actorSubject", actor.subject())
                .update();
        return new IssuedAuthorization(token, expiresAt);
    }

    @Transactional
    public void consume(String rawToken, String operation, String payload) {
        consumeMatchingReadyAuthorization(rawToken, operation, payload);
    }

    /**
     * Parent lifecycle seam: consume only while the caller's parent-creation transaction is active.
     * This deliberately does not start or independently commit a transaction. The single guarded
     * UPDATE is the database-level replay/concurrency gate, identical to standalone consumption.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void consumeParentAuthorizationInCallerTransaction(String rawToken, String operation, String payload) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Parent authorization consumption requires the caller transaction");
        }
        String normalizedOperation = normalizeOperation(operation);
        if (!"AUTONOMOUS_PARENT_PLANNING".equals(normalizedOperation)
                && !"AUTONOMOUS_PARENT_EXECUTION".equals(normalizedOperation)) {
            throw new IllegalArgumentException("Unsupported parent authorization phase");
        }
        consumeMatchingReadyAuthorization(rawToken, normalizedOperation, payload);
    }

    private void consumeMatchingReadyAuthorization(String rawToken, String operation, String payload) {
        DirectorIdentity.Actor actor = DirectorIdentity.requireDirector();
        if (rawToken == null || rawToken.isBlank()) {
            throw previewRequired();
        }

        UUID token;
        try {
            token = UUID.fromString(rawToken.trim());
        } catch (IllegalArgumentException ex) {
            throw previewRequired();
        }

        String normalizedOperation = normalizeOperation(operation);
        String payloadHash = hash(payload);
        int updated = jdbc.sql("""
                update ai_preview_authorization
                set status='CONSUMED', consumed_at=now()
                where id=:id
                  and operation=:operation
                  and payload_hash=:payloadHash
                  and actor_issuer=:actorIssuer
                  and actor_subject=:actorSubject
                  and status='READY'
                  and expires_at > now()
                """)
                .param("id", token)
                .param("operation", normalizedOperation)
                .param("payloadHash", payloadHash)
                .param("actorIssuer", actor.issuer())
                .param("actorSubject", actor.subject())
                .update();

        if (updated == 1) return;

        jdbc.sql("""
                update ai_preview_authorization
                set status='EXPIRED'
                where id=:id and status='READY' and expires_at <= now()
                  and actor_issuer=:actorIssuer and actor_subject=:actorSubject
                """)
                .param("id", token)
                .param("actorIssuer", actor.issuer())
                .param("actorSubject", actor.subject())
                .update();

        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "This paid action does not have a valid matching preview authorization. Preview the exact action again; authorizations are single-use and expire after five minutes."
        );
    }

    @Transactional
    public AutoCloseable consumeResearchGatewayLease(String rawToken,String payload,UUID episodeId,UUID callId,String model) {
        if(episodeId==null || com.architecturalthinking.mediaos.workflow.ProductionOverviewService.EPISODE_ID.equals(episodeId)
            || model==null || !model.startsWith("deepseek-")) throw previewRequired();
        consume(rawToken,"EPISODE_SCOPED_RESEARCH",payload);
        return AiGatewayLease.open(callId,rawToken,episodeId.toString(),"EPISODE_SCOPED_RESEARCH",model,9000);
    }
    @Transactional
    public AutoCloseable consumeShotRevisionGatewayLease(String rawToken,String payload,UUID episodeId,UUID callId,String model) {
        if(episodeId==null || com.architecturalthinking.mediaos.workflow.ProductionOverviewService.EPISODE_ID.equals(episodeId)
            || model==null || !model.startsWith("deepseek-")) throw previewRequired();
        AiGatewayCostConsent.requireBinding(payload);
        consume(rawToken,"SHOT_REVISION_REVISE",payload);
        return AiGatewayLease.open(callId,rawToken,episodeId.toString(),"SHOT_REVISION_REVISE",model,5500);
    }
    public String directorPayload(String mode, String message) {
        return normalizeOperation(mode) + "\n" + clean(message);
    }

    public String creativePayload(String stageKey, String action, String message) {
        String base = normalizeOperation(stageKey) + "|" + normalizeOperation(action);
        return "REVISE".equals(normalizeOperation(action)) ? base + "\n" + clean(message) : base;
    }

    public String episodeCreativePayload(UUID episodeId, String stageKey, String action,
                                         String message, int expectedRevision, int upstreamRevision) {
        if (episodeId == null || expectedRevision < 0 || upstreamRevision < 1)
            throw new IllegalArgumentException("Scoped AI preview requires an episode, draft revision and locked upstream revision.");
        return "EPISODE=" + episodeId
                + "|STAGE=" + normalizeOperation(stageKey)
                + "|ACTION=" + normalizeOperation(action)
                + "|DRAFT_REVISION=" + expectedRevision
                + "|UPSTREAM_REVISION=" + upstreamRevision
                + "\\n" + clean(message);
    }

    public String topicPayload() {
        return "TOPIC_CANDIDATES";
    }

    public String episodeBuildPayload() {
        return "EPISODE_BUILD_START";
    }

    public String episodeBuildRetryPayload() {
        return "EPISODE_BUILD_RETRY";
    }

    private ResponseStatusException previewRequired() {
        return new ResponseStatusException(
                HttpStatus.PRECONDITION_REQUIRED,
                "Preview required. MediaOS will not execute a paid AI action without a fresh one-time zero-token preview authorization."
        );
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(clean(value).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    private String normalizeOperation(String value) {
        return clean(value).toUpperCase();
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
