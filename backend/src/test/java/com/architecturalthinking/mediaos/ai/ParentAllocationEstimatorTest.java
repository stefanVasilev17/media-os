package com.architecturalthinking.mediaos.ai;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ParentAllocationEstimatorTest {
    private static final String SHA = "a".repeat(64);
    private static final String COMMIT = "b".repeat(40);
    private static final String MODEL = EngineeringDailyPolicy.FLASH;
    private static final String ROUTE = EngineeringDailyPolicy.FLASH_ROUTE;

    private ParentAllocationEstimator.Identity identity() {
        return new ParentAllocationEstimator.Identity(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "director:stable", UUID.fromString("00000000-0000-0000-0000-000000000002"),
                UUID.fromString("00000000-0000-0000-0000-000000000003"), SHA, COMMIT, SHA, SHA);
    }

    private ParentAllocationEstimator.VerifiedPricing pricing(long uncached, long cached, long output) {
        return new ParentAllocationEstimator.VerifiedPricing(ROUTE, MODEL, uncached, cached, output);
    }

    private ParentAllocationEstimator.Input input(long inputTokens, long outputTokens, int calls,
                                                   long bound, ParentAllocationEstimator.PricingEvidence evidence) {
        return new ParentAllocationEstimator.Input(identity(), ROUTE, MODEL, evidence,
                inputTokens, outputTokens, calls, bound);
    }

    @Test void computesConservativeUpwardRoundedPricingAndParentMaximum() {
        var input = input(100, 1000, 3, 20, pricing(3_000, 0, 1_200));
        var estimate = ParentAllocationEstimator.estimate(input);
        assertEquals(2, estimate.pricedMaximumMicrosPerCall()); // 0.3 + 1.2 micros, rounded up
        assertEquals(20, estimate.chargeBoundMicrosPerCall());
        assertEquals(60, estimate.parentAllocatedMicros());
        assertEquals(64, estimate.bindingSha256().length());
        assertTrue(ParentAllocationEstimator.verifies(estimate, input));
    }

    @Test void roundsAnyPositiveFractionUpAndUsesUncachedRateForMaximum() {
        var input = input(1, 0, 2, 7, pricing(1, 0, 0));
        assertEquals(1, ParentAllocationEstimator.estimate(input).pricedMaximumMicrosPerCall());
        var discounted = input(1, 1, 1, 7, pricing(1_000_000, 1, 1_000_000));
        assertEquals(2, ParentAllocationEstimator.estimate(discounted).pricedMaximumMicrosPerCall());
    }

    @Test void acceptsExplicitlyVerifiedZeroPricingWithoutTreatingMissingAsZero() {
        var verifiedFree = input(1_000_000, 24_576, 4, 1, pricing(0, 0, 0));
        var estimate = ParentAllocationEstimator.estimate(verifiedFree);
        assertEquals(0, estimate.pricedMaximumMicrosPerCall());
        assertEquals(4, estimate.parentAllocatedMicros()); // verified price is zero; trusted gateway cap remains the exposure ceiling
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(0, 0, 1, 1, new ParentAllocationEstimator.MissingPricing(ROUTE, MODEL))));
    }

    @Test void bindsIdentityInputsAndRejectsTampering() {
        var input = input(10, 20, 2, 50, pricing(100_000, 0, 200_000));
        var estimate = ParentAllocationEstimator.estimate(input);
        var otherActor = new ParentAllocationEstimator.Identity(identity().parentId(), "director:other",
                identity().auditId(), identity().approvalId(), SHA, COMMIT, SHA, SHA);
        var changed = new ParentAllocationEstimator.Input(otherActor, ROUTE, MODEL, pricing(100_000, 0, 200_000),
                10, 20, 2, 50);
        assertFalse(ParentAllocationEstimator.verifies(estimate, changed));
        assertFalse(ParentAllocationEstimator.verifies(null, input));
        assertNotEquals(estimate.bindingSha256(), ParentAllocationEstimator.estimate(changed).bindingSha256());
    }

    @Test void rejectsInvalidIdentityAndPricingIdentity() {
        assertThrows(IllegalArgumentException.class, () -> new ParentAllocationEstimator.Identity(
                UUID.randomUUID(), " ", UUID.randomUUID(), UUID.randomUUID(), SHA, COMMIT, SHA, SHA));
        assertThrows(IllegalArgumentException.class, () -> new ParentAllocationEstimator.Identity(
                UUID.randomUUID(), "actor", UUID.randomUUID(), UUID.randomUUID(), "bad", COMMIT, SHA, SHA));
        assertThrows(IllegalArgumentException.class, () -> pricing(1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(input(
                1, 1, 1, 10, new ParentAllocationEstimator.VerifiedPricing("other-route", MODEL, 1, 0, 1))));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(input(
                1, 1, 1, 10, new ParentAllocationEstimator.VerifiedPricing(ROUTE, "other-model", 1, 0, 1))));
    }

    @Test void rejectsUnsupportedRouteModelBoundsAndPricingAboveChargeBound() {
        var valid = input(1, 1, 1, 1, pricing(1_000_000, 0, 1_000_000));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                new ParentAllocationEstimator.Input(identity(), "untrusted-route", MODEL, pricing(1, 0, 1), 1, 1, 1, 10)));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                new ParentAllocationEstimator.Input(identity(), ROUTE, "untrusted-model", pricing(1, 0, 1), 1, 1, 1, 10)));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                new ParentAllocationEstimator.Input(identity(), ROUTE, MODEL, pricing(1, 0, 1), 1_000_001, 1, 1, 10)));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                new ParentAllocationEstimator.Input(identity(), ROUTE, MODEL, pricing(1, 0, 1), 1,
                        EngineeringDailyPolicy.MAX_OUTPUT + 1L, 1, 10)));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(valid));
    }

    @Test void rejectsNegativeZeroCallAndOverflowBounds() {
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(-1, 0, 1, 10, pricing(0, 0, 0))));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(0, 0, 0, 10, pricing(0, 0, 0))));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(0, 0, 1, -1, pricing(0, 0, 0))));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(0, 0, 1, 0, pricing(0, 0, 0))));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(1_000_000, 1, 1, EngineeringDailyPolicy.cap(MODEL, EngineeringDailyPolicy.MAX_OUTPUT),
                        pricing(Long.MAX_VALUE, 0, Long.MAX_VALUE))));
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(0, 0, 24, Long.MAX_VALUE / 2, pricing(0, 0, 0))));
    }

    @Test void refusesAChargeBoundThatCannotRepresentGatewayPricing() {
        assertThrows(IllegalArgumentException.class, () -> ParentAllocationEstimator.estimate(
                input(100, 100, 1, 0, pricing(1_000_000, 0, 1_000_000))));
    }
}
