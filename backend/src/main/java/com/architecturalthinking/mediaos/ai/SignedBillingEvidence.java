package com.architecturalthinking.mediaos.ai;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.time.*;

public final class SignedBillingEvidence {
    private final PublicKey signer;
    private final Clock clock;
    public SignedBillingEvidence(PublicKey signer,Clock clock) {
        this.signer=Objects.requireNonNull(signer);
        this.clock=Objects.requireNonNull(clock);
    }
    public record Receipt(UUID reservationId,String evidenceId,long chargeMicros,Instant issuedAt,String signature) {}
    static byte[] canonical(Receipt r) {
        return ("MEDIAOS_BILLING_RECEIPT_V1\n"+r.reservationId()+"\n"+r.evidenceId()+"\n"+r.chargeMicros()+"\n"+r.issuedAt()).getBytes(StandardCharsets.UTF_8);
    }
    public boolean verify(Receipt receipt) {
        if(receipt==null || receipt.reservationId()==null || receipt.evidenceId()==null ||
           !receipt.evidenceId().matches("[A-Za-z0-9._:-]{1,160}") || receipt.chargeMicros()<0 ||
           receipt.issuedAt()==null || receipt.issuedAt().isAfter(clock.instant()) ||
           receipt.signature()==null || receipt.signature().length()>160) return false;
        try {
            var verifier=Signature.getInstance("Ed25519");
            verifier.initVerify(signer);
            verifier.update(canonical(receipt));
            return verifier.verify(Base64.getDecoder().decode(receipt.signature()));
        } catch(GeneralSecurityException | IllegalArgumentException e){return false;}
    }
    public void reconcile(JdbcAiBudget budget,Receipt receipt) {
        if(!verify(receipt)) throw new IllegalArgumentException("BILLING_EVIDENCE_SIGNATURE_DENIED");
        budget.reconcile(new JdbcAiBudget.Reconciliation(receipt.reservationId(),receipt.evidenceId(),receipt.chargeMicros()),
            evidence->verify(receipt) && evidence.reservationId().equals(receipt.reservationId()) &&
            evidence.evidenceId().equals(receipt.evidenceId()) && evidence.chargeMicros()==receipt.chargeMicros());
    }
}
