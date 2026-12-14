package com.architecturalthinking.mediaos.workflow;

import java.security.MessageDigest;
import java.util.HexFormat;

/** Final publication admission only. A private Director review is not publication approval. */
public final class Ep0072IndependentQaAdmission {
    // There is no independent QA receipt in the evidence supplied so far. Never invent or self-approve it.
    // A future reviewed release must verify the reviewer, findings, and exact source hashes before pinning the real receipt.
    private static final String VERIFIED_RECEIPT_SHA256 = "";
    private Ep0072IndependentQaAdmission() {}
    /** Classification only; callers must separately enforce all runtime and Director authorization checks. */
    public static boolean isDirectorReview(java.util.Map<String,Object> inputProps) {
        return inputProps != null && "DIRECTOR_REVIEW".equals(inputProps.get("renderPurpose"));
    }
    public static boolean verified() {
        if (!VERIFIED_RECEIPT_SHA256.matches("[a-f0-9]{64}")) return false;
        try (var in = Ep0072IndependentQaAdmission.class.getResourceAsStream("/admission/ep0072-v2-independent-qa.json")) {
            if (in == null) return false;
            byte[] receipt = in.readNBytes(65537);
            return receipt.length > 0 && receipt.length <= 65536 && VERIFIED_RECEIPT_SHA256.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(receipt)));
        } catch (Exception unavailable) { return false; }
    }
}
