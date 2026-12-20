package com.architecturalthinking.mediaos.ai;

import java.math.BigInteger;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Deterministic, side-effect-free FC-01 estimator for the maximum parent allocation.
 * The caller must supply trusted, immutable policy and pricing evidence; this class
 * never fetches configuration, authorizes work, reserves funds, or dispatches a call.
 */
public final class ParentAllocationEstimator {
    private static final BigInteger MICROS_PER_MILLION = BigInteger.valueOf(1_000_000L);
    private static final int MAX_PARENT_CALLS = 24;

    private ParentAllocationEstimator() {}

    /** Immutable identity to which the allocation is bound. Digests are lowercase SHA-256. */
    public record Identity(UUID parentId, String actorId, UUID auditId, UUID approvalId,
                           String instructionSha, String baseCommit, String catalogSha, String policySha) {
        public Identity {
            if (parentId == null || auditId == null || approvalId == null
                    || actorId == null || actorId.isBlank() || actorId.length() > 200
                    || !sha256(instructionSha) || baseCommit == null || !baseCommit.matches("[0-9a-f]{40}")
                    || !sha256(catalogSha) || !sha256(policySha)) {
                throw new IllegalArgumentException("Invalid parent allocation identity");
            }
        }
    }

    /** Pricing is explicitly either verified or absent; absent pricing is never zero pricing. */
    public sealed interface PricingEvidence permits VerifiedPricing, MissingPricing {}

    public record VerifiedPricing(String routeId, String model,
                                  long uncachedInputMicrosPerMillion,
                                  long cachedInputMicrosPerMillion,
                                  long outputMicrosPerMillion) implements PricingEvidence {
        public VerifiedPricing {
            if (routeId == null || routeId.isBlank() || model == null || model.isBlank()
                    || uncachedInputMicrosPerMillion < 0 || cachedInputMicrosPerMillion < 0
                    || outputMicrosPerMillion < 0
                    || cachedInputMicrosPerMillion > uncachedInputMicrosPerMillion) {
                throw new IllegalArgumentException("Invalid verified parent allocation pricing");
            }
        }
    }

    /** A marker for unavailable trusted pricing, deliberately distinct from all-zero rates. */
    public record MissingPricing(String routeId, String model) implements PricingEvidence {
        public MissingPricing {
            if (routeId == null || routeId.isBlank() || model == null || model.isBlank()) {
                throw new IllegalArgumentException("Invalid missing-pricing identity");
            }
        }
    }

    /** Bounds must come from trusted route/policy configuration, not from a preview caller. */
    public record Input(Identity identity, String routeId, String model, PricingEvidence pricing,
                        long maxInputTokensPerCall, long maxOutputTokensPerCall,
                        int maxCalls, long chargeBoundMicrosPerCall) {}

    /** Per-call pricing maximum is rounded up; parent allocation uses the trusted positive per-call cap. */
    public record Estimate(Identity identity, String routeId, String model,
                           long maxInputTokensPerCall, long maxOutputTokensPerCall,
                           int maxCalls, long pricedMaximumMicrosPerCall,
                           long chargeBoundMicrosPerCall, long parentAllocatedMicros,
                           String bindingSha256) {}

    /**
     * Estimates a parent allocation for repeated calls of one supported route/model.
     * Every call is bounded by the gateway charge cap; a higher priced maximum rejects.
     */
    public static Estimate estimate(Input input) {
        validate(input);
        VerifiedPricing rates = (VerifiedPricing) input.pricing();
        long pricedPerCall = pricedMaximumMicros(input.maxInputTokensPerCall(),
                input.maxOutputTokensPerCall(), rates);
        if (pricedPerCall > input.chargeBoundMicrosPerCall()) {
            throw new IllegalArgumentException("Trusted gateway charge bound is below priced token maximum");
        }
        long allocation;
        try {
            allocation = Math.multiplyExact((long) input.maxCalls(), input.chargeBoundMicrosPerCall());
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("Parent allocation overflows signed micros range", overflow);
        }
        String binding = binding(input, pricedPerCall, allocation);
        return new Estimate(input.identity(), input.routeId(), input.model(), input.maxInputTokensPerCall(),
                input.maxOutputTokensPerCall(), input.maxCalls(), pricedPerCall,
                input.chargeBoundMicrosPerCall(), allocation, binding);
    }

    /** Recomputes the estimate and requires exact equality, including identity and input digest. */
    public static boolean verifies(Estimate estimate, Input input) {
        if (estimate == null || input == null) return false;
        try {
            return estimate.equals(estimate(input));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private static void validate(Input input) {
        if (input == null || input.identity() == null || input.routeId() == null || input.model() == null
                || input.pricing() == null || input.maxInputTokensPerCall() < 0
                || input.maxOutputTokensPerCall() < 0 || input.maxCalls() < 1
                || input.maxCalls() > MAX_PARENT_CALLS || input.chargeBoundMicrosPerCall() <= 0) {
            throw new IllegalArgumentException("Invalid parent allocation estimator input");
        }
        boolean supported = (EngineeringDailyPolicy.FLASH.equals(input.model())
                    && EngineeringDailyPolicy.FLASH_ROUTE.equals(input.routeId()))
                || (EngineeringDailyPolicy.PRO.equals(input.model())
                    && EngineeringDailyPolicy.PRO_ROUTE.equals(input.routeId()));
        if (!supported || input.maxInputTokensPerCall() > 1_000_000L
                || input.maxOutputTokensPerCall() > EngineeringDailyPolicy.MAX_OUTPUT
                || input.chargeBoundMicrosPerCall() > EngineeringDailyPolicy.cap(input.model(), EngineeringDailyPolicy.MAX_OUTPUT)) {
            throw new IllegalArgumentException("Unsupported parent allocation route, model, or token bounds");
        }
        if (!(input.pricing() instanceof VerifiedPricing pricing)) {
            throw new IllegalArgumentException("Verified pricing is required; missing pricing is not zero cost");
        }
        if (!input.routeId().equals(pricing.routeId()) || !input.model().equals(pricing.model())) {
            throw new IllegalArgumentException("Pricing identity does not match trusted route and model");
        }
    }

    private static long pricedMaximumMicros(long inputTokens, long outputTokens, VerifiedPricing rates) {
        // Cached-input discounts are deliberately not assumed for a conservative maximum.
        BigInteger inputCost = BigInteger.valueOf(inputTokens)
                .multiply(BigInteger.valueOf(rates.uncachedInputMicrosPerMillion()));
        BigInteger outputCost = BigInteger.valueOf(outputTokens)
                .multiply(BigInteger.valueOf(rates.outputMicrosPerMillion()));
        BigInteger numerator = inputCost.add(outputCost);
        BigInteger roundedUp = numerator.add(MICROS_PER_MILLION.subtract(BigInteger.ONE))
                .divide(MICROS_PER_MILLION);
        try {
            return roundedUp.longValueExact();
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("Priced per-call maximum overflows signed micros range", overflow);
        }
    }

    private static String binding(Input input, long pricedPerCall, long allocation) {
        VerifiedPricing rates = (VerifiedPricing) input.pricing();
        String[] fields = {
                input.identity().parentId().toString(), input.identity().actorId(), input.identity().auditId().toString(),
                input.identity().approvalId().toString(), input.identity().instructionSha(), input.identity().baseCommit(),
                input.identity().catalogSha(), input.identity().policySha(), input.routeId(), input.model(),
                Long.toString(rates.uncachedInputMicrosPerMillion()), Long.toString(rates.cachedInputMicrosPerMillion()),
                Long.toString(rates.outputMicrosPerMillion()), Long.toString(input.maxInputTokensPerCall()),
                Long.toString(input.maxOutputTokensPerCall()), Integer.toString(input.maxCalls()),
                Long.toString(pricedPerCall), Long.toString(input.chargeBoundMicrosPerCall()), Long.toString(allocation)};
        try {
            var bytes = new ByteArrayOutputStream();
            try (var data = new DataOutputStream(bytes)) {
                for (String field : fields) {
                    byte[] encoded = field.getBytes(StandardCharsets.UTF_8);
                    data.writeInt(encoded.length);
                    data.write(encoded);
                }
            }
            return digest(bytes.toByteArray());
        } catch (IOException impossibleForMemoryStream) {
            throw new IllegalStateException("Could not encode allocation binding", impossibleForMemoryStream);
        }
    }

    private static boolean sha256(String value) {
        return value != null && value.matches("[0-9a-f]{64}");
    }

    private static String digest(byte[] value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("JVM SHA-256 implementation unavailable", impossible);
        }
    }
}
