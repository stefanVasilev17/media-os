package com.architecturalthinking.mediaos.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.io.StringReader;
import java.security.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

class FinalGatewayContractTest {
    @Test void routeScopeCannotCrossAgents() {
        assertTrue(com.architecturalthinking.mediaos.system.AiGatewayLease.routeAllowed("research","EPISODE_SCOPED_RESEARCH"));
        assertTrue(com.architecturalthinking.mediaos.system.AiGatewayLease.routeAllowed("creative","SCRIPT_GENERATE"));
        assertTrue(com.architecturalthinking.mediaos.system.AiGatewayLease.routeAllowed("topic","TOPIC_CANDIDATES"));
        assertFalse(com.architecturalthinking.mediaos.system.AiGatewayLease.routeAllowed("research","DIRECTOR_DISCUSS"));
        assertFalse(com.architecturalthinking.mediaos.system.AiGatewayLease.routeAllowed("topic","EPISODE_SCOPED_RESEARCH"));
    }
    @Test void receiptTamperingRejected() throws Exception {
        var key=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var time=Instant.parse("2026-12-18T12:00:00Z");
        var verifier=new SignedBillingEvidence(key.getPublic(),Clock.fixed(time,ZoneOffset.UTC));
        var receipt=new SignedBillingEvidence.Receipt(UUID.randomUUID(),"invoice-1",5,time,"");
        var sig=Signature.getInstance("Ed25519");sig.initSign(key.getPrivate());sig.update(SignedBillingEvidence.canonical(receipt));
        String encoded=Base64.getEncoder().encodeToString(sig.sign());
        assertTrue(verifier.verify(new SignedBillingEvidence.Receipt(receipt.reservationId(),receipt.evidenceId(),5,time,encoded)));
        assertFalse(verifier.verify(new SignedBillingEvidence.Receipt(receipt.reservationId(),receipt.evidenceId(),0,time,encoded)));
        assertFalse(verifier.verify(new SignedBillingEvidence.Receipt(UUID.randomUUID(),receipt.evidenceId(),5,time,encoded)));
    }
    @Test void sseEventDeliveredBeforeTerminalValidation() {
        var events=new ArrayList<Event>();
        String truncated="data: {\"id\":\"s\",\"choices\":[{\"delta\":{\"content\":\"hello\"}}]}\n\n";
        assertThrows(java.io.IOException.class,()->DeepSeekSse.collect(new StringReader(truncated),new ObjectMapper(),events::add));
        assertEquals(List.of(new TextDelta("hello")),events);
    }
    @Test void configuredSignerMustMatchExactPinnedFingerprint() throws Exception {
        var key=KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPublic();
        var encoded=Base64.getEncoder().encodeToString(key.getEncoded());
        var digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getEncoded()));
        assertArrayEquals(key.getEncoded(),BillingReconciliationController.pinnedKey(encoded,digest).getEncoded());
        assertThrows(IllegalStateException.class,()->BillingReconciliationController.pinnedKey(encoded,"0".repeat(64)));
        assertThrows(IllegalStateException.class,()->BillingReconciliationController.pinnedKey("",""));
    }
}
