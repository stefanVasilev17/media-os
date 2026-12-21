package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

/** Disabled unless an operator provisions a trusted, account-specific receipt signer. */
@RestController
@RequestMapping("/api/v1/system/ai-billing")
@ConditionalOnProperty(name="mediaos.ai.billing-reconciliation.enabled",havingValue="true")
public final class BillingReconciliationController {
    private final SignedBillingEvidence verifier;
    private final JdbcAiBudget budget;

    public BillingReconciliationController(DataSource source,
            @Value("${mediaos.ai.billing-reconciliation.public-key:}") String key,
            @Value("${mediaos.ai.billing-reconciliation.public-key-sha256:}") String fingerprint) {
        this.verifier=new SignedBillingEvidence(pinnedKey(key,fingerprint),Clock.systemUTC());
        this.budget=new JdbcAiBudget(source);
    }

    static PublicKey pinnedKey(String encoded,String fingerprint) {
        try {
            if(encoded.length()>512 || !fingerprint.matches("[a-f0-9]{64}"))
                throw new IllegalArgumentException();
            byte[] bytes=Base64.getDecoder().decode(encoded);
            String actual=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            if(!actual.equals(fingerprint)) throw new IllegalArgumentException();
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(bytes));
        } catch(GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("BILLING_SIGNER_CONFIGURATION_DENIED");
        }
    }

    @PostMapping("/reconcile")
    public Map<String,Object> reconcile(@RequestBody SignedBillingEvidence.Receipt receipt,jakarta.servlet.http.HttpServletRequest request) {
        DirectorIdentity.requireDirector();
        if(receipt==null || receipt.reservationId()==null || !receipt.reservationId().equals(request.getAttribute("MEDIA_OS_BILLING_RESERVATION"))
                || !(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> audit)
                || !(audit.get("auditId") instanceof java.util.UUID))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"BILLING_PREFLIGHT_REQUIRED");
        if(!verifier.verify(receipt)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"BILLING_EVIDENCE_DENIED");
        try {
            verifier.reconcile(budget,receipt);
        } catch(IllegalStateException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"BILLING_RECONCILIATION_DENIED");
        }
        return Map.of("reservationId",receipt.reservationId(),"status","SETTLED");
    }
}
