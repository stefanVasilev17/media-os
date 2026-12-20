package com.architecturalthinking.mediaos.control;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ParentPlanPolicyTest {
    private static final String BASE = "0123456789abcdef0123456789abcdef01234567";
    private static final String CATALOG_SHA = ParentPlanPolicy.instructionSha("catalog-v1");
    private static final String JAVA = "backend/src/main/java/com/architecturalthinking/mediaos/control/extension/Helper.java";
    private static final String FRONTEND = "frontend/src/styles/controlCenter.css";
    private static final String TEST = "backend/src/test/java/com/architecturalthinking/mediaos/control/extension/HelperTest.java";
    private static final ParentPlanPolicy.ExecutionLimits LIMITS = new ParentPlanPolicy.ExecutionLimits(5, 8, 2, 24, 12_000_000);

    private ParentPlanPolicy.Input input() {
        return new ParentPlanPolicy.Input(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "Implement a bounded helper and its UI test", "director@example.test",
                UUID.fromString("00000000-0000-0000-0000-000000000002"),
                UUID.fromString("00000000-0000-0000-0000-000000000003"), BASE, CATALOG_SHA, LIMITS,
                3, 11, 5_000_000, new ParentPlanPolicy.Allocation(2, 500_000));
    }

    private ParentPlanPolicy.Input inputForChildren(int children) {
        return new ParentPlanPolicy.Input(input().parentId(), input().instruction(), input().actorId(), input().auditId(), input().approvalId(),
                BASE, CATALOG_SHA, LIMITS, children, 24, 12_000_000, new ParentPlanPolicy.Allocation(2, 500_000));
    }

    private String plan(List<Map<String, Object>> packages) {
        return plan(packages, "No production writes; retain existing security boundaries.");
    }

    private String plan(List<Map<String, Object>> packages, String constraints) {
        return ControlAutonomousPolicy.json(Map.of("schemaVersion", 1,
                "parentInstructionSha", ParentPlanPolicy.instructionSha(input().instruction()),
                "baseCommit", BASE, "catalogSha", CATALOG_SHA,
                "sharedConstraints", constraints,
                "packages", packages));
    }

    private Map<String, Object> pkg(String key, String role, String path, List<String> deps) {
        return Map.of("key", key, "instruction", "Implement the bounded change for " + key,
                "role", role, "paths", List.of(path), "sourceInputs", List.of(path), "dependsOn", deps,
                "maxCalls", 3, "maxMicros", 1_000_000L);
    }

    private Map<String, Object> withSourceInput(Map<String, Object> pkg, String sourceInput) {
        var copy = new LinkedHashMap<>(pkg);
        copy.put("sourceInputs", List.of(sourceInput));
        return copy;
    }

    private List<Map<String, Object>> validGraph() {
        return List.of(pkg("java-core", "java", JAVA, List.of()),
                pkg("ui-view", "frontend", FRONTEND, List.of("java-core")),
                pkg("test-suite", "test", TEST, List.of("java-core")));
    }

    @Test void validatesCanonicalBoundPlanAndDeterministicTopologicalOrder() {
        var validated = ParentPlanPolicy.canonicalizeAndValidatePlan(plan(validGraph()), input(), List.of(JAVA, FRONTEND, TEST));
        assertEquals(List.of("java-core", "ui-view", "test-suite"), validated.packages().stream().map(ParentPlanPolicy.Package::key).toList());
        var roundTrip = ParentPlanPolicy.canonicalizeAndValidatePlan(ParentPlanPolicy.canonicalPlanJson(validated), input(), List.of(JAVA, FRONTEND, TEST));
        assertEquals(validated, roundTrip);
        assertEquals(ParentPlanPolicy.planSha(validated), ParentPlanPolicy.planSha(roundTrip));
        assertEquals("java", validated.packages().get(0).role());
    }

    @Test void acceptsV158MaximumFivePackagesAndRejectsSixBeforePersistenceBoundary() {
        var five = List.of(pkg("a", "java", JAVA, List.of()), pkg("b", "frontend", FRONTEND, List.of()),
                pkg("c", "test", TEST, List.of("a")), pkg("d", "java", JAVA, List.of("b")),
                pkg("e", "frontend", FRONTEND, List.of("a", "b")));
        var accepted = ParentPlanPolicy.canonicalizeAndValidatePlan(plan(five), inputForChildren(5), List.of(JAVA, FRONTEND, TEST));
        assertEquals(5, accepted.packages().size());
        var six = new ArrayList<>(five);
        six.add(pkg("f", "java", JAVA, List.of("e")));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(six), inputForChildren(5), List.of(JAVA, FRONTEND, TEST)));
        assertEquals(5, ParentPlanPolicy.MAX_PACKAGES);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateLimits(
                new ParentPlanPolicy.ExecutionLimits(6, 8, 2, 24, 12_000_000)));
    }

    @Test void enforcesSixPackageDagDepthBoundaryAndRejectsOneBeyond() {
        var chain = new ArrayList<ParentPlanPolicy.Package>();
        for (int i = 0; i < 6; i++) chain.add(new ParentPlanPolicy.Package("p" + i, "work", "java", List.of(JAVA), List.of(JAVA),
                i == 0 ? List.of() : List.of("p" + (i - 1)), new ParentPlanPolicy.Allocation(3, 1)));
        assertDoesNotThrow(() -> ParentPlanPolicy.validateDagDepth(chain));
        chain.add(new ParentPlanPolicy.Package("p6", "work", "java", List.of(JAVA), List.of(JAVA), List.of("p5"), new ParentPlanPolicy.Allocation(3, 1)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateDagDepth(chain));
    }

    @Test void requiresImplementationPackageAndAllowsIndependentBranchesAndMultipleRoots() {
        var validationOnly = List.of(pkg("test-a", "test", TEST, List.of()), pkg("test-b", "test", TEST, List.of("test-a")));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(validationOnly), input(), List.of(TEST)));

        var independent = List.of(pkg("java-root", "java", JAVA, List.of()),
                pkg("java-tests", "test", TEST, List.of("java-root")),
                pkg("frontend-root", "frontend", FRONTEND, List.of()),
                pkg("frontend-followup", "java", JAVA, List.of("frontend-root")));
        var accepted = ParentPlanPolicy.canonicalizeAndValidatePlan(plan(independent), inputForChildren(4), List.of(JAVA, FRONTEND, TEST));
        assertEquals(List.of("java-root", "java-tests", "frontend-root", "frontend-followup"),
                accepted.packages().stream().map(ParentPlanPolicy.Package::key).toList());
        var orphan = List.of(pkg("java-root", "java", JAVA, List.of()), pkg("frontend-root", "frontend", FRONTEND, List.of()));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(orphan), input(), List.of(JAVA, FRONTEND)));
    }

    @Test void duplicateDependencyEdgesAreRejected() {
        var graph = List.of(pkg("java-root", "java", JAVA, List.of()),
                pkg("java-tests", "test", TEST, List.of("java-root", "java-root")));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(graph), input(), List.of(JAVA, TEST)));
    }

    @Test void topologicalOrderIsStableAndRejectsCycleAndUnknownDependency() {
        var a = new ParentPlanPolicy.Package("a", "a", "java", List.of(JAVA), List.of(JAVA), List.of(), new ParentPlanPolicy.Allocation(3, 1));
        var b = new ParentPlanPolicy.Package("b", "b", "java", List.of(JAVA), List.of(JAVA), List.of("a"), new ParentPlanPolicy.Allocation(3, 1));
        var c = new ParentPlanPolicy.Package("c", "c", "java", List.of(JAVA), List.of(JAVA), List.of("a"), new ParentPlanPolicy.Allocation(3, 1));
        assertEquals(List.of("a", "b", "c"), ParentPlanPolicy.topologicalOrder(List.of(a, b, c)).stream().map(ParentPlanPolicy.Package::key).toList());
        var cycleA = new ParentPlanPolicy.Package("a", "a", "java", List.of(JAVA), List.of(JAVA), List.of("b"), a.allocation());
        var cycleB = new ParentPlanPolicy.Package("b", "b", "java", List.of(JAVA), List.of(JAVA), List.of("a"), b.allocation());
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.topologicalOrder(List.of(cycleA, cycleB)));
        var unknown = new ParentPlanPolicy.Package("x", "x", "java", List.of(JAVA), List.of(JAVA), List.of("absent"), a.allocation());
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.topologicalOrder(List.of(unknown)));
    }

    @Test void bindsEachPackageSourceInputToDeclaredReadableCatalog() {
        var valid = ParentPlanPolicy.canonicalizeAndValidatePlan(plan(validGraph()), input(), List.of(JAVA, FRONTEND, TEST));
        assertEquals(List.of(JAVA), valid.packages().get(0).sourceInputs());
        var undeclared = new ArrayList<>(validGraph());
        var first = new LinkedHashMap<>(undeclared.get(0)); first.put("sourceInputs", List.of(TEST)); undeclared.set(0, first);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(plan(undeclared), input(), List.of(JAVA, FRONTEND)));
        var duplicate = new ArrayList<>(validGraph());
        first = new LinkedHashMap<>(duplicate.get(0)); first.put("sourceInputs", List.of(JAVA, JAVA)); duplicate.set(0, first);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(plan(duplicate), input(), List.of(JAVA, FRONTEND, TEST)));
        var unreadable = new ArrayList<>(validGraph());
        String unreadableCatalogPath = "backend/src/main/resources/application.yml";
        first = new LinkedHashMap<>(unreadable.get(0)); first.put("sourceInputs", List.of(unreadableCatalogPath)); unreadable.set(0, first);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(unreadable), input(), List.of(JAVA, FRONTEND, TEST, unreadableCatalogPath)));
        var missingField = new ArrayList<>(validGraph());
        first = new LinkedHashMap<>(missingField.get(0)); first.remove("sourceInputs"); missingField.set(0, first);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(plan(missingField), input(), List.of(JAVA, FRONTEND, TEST)));
    }

    @Test void rejectsCredentialLikePackageAndInheritedConstraintText() {
        var credential = new ArrayList<>(validGraph());
        var first = new LinkedHashMap<>(credential.get(0)); first.put("instruction", "Use ghp_" + "A".repeat(24)); credential.set(0, first);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(plan(credential), input(), List.of(JAVA, FRONTEND, TEST)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(validGraph(), "Do not reveal sk-" + "A".repeat(24)), input(), List.of(JAVA, FRONTEND, TEST)));
    }

    @Test void rejectsMultibytePlanThatExceedsUtf8ByteCeiling() {
        var large = new ArrayList<>(List.of(pkg("a", "java", JAVA, List.of()), pkg("b", "frontend", FRONTEND, List.of("a")),
                pkg("c", "test", TEST, List.of("a")), pkg("d", "java", JAVA, List.of("b")),
                pkg("e", "frontend", FRONTEND, List.of("c"))));
        for (int i = 0; i < large.size(); i++) {
            var row = new LinkedHashMap<>(large.get(i));
            row.put("instruction", "界".repeat(11_990));
            large.set(i, row);
        }
        String json = plan(large, "界".repeat(4_000));
        assertTrue(json.length() < 192_000);
        assertTrue(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 192_000);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                json, inputForChildren(5), List.of(JAVA, FRONTEND, TEST)));
    }

    @Test void preservesInheritedRestrictionsVerbatimInCanonicalPlan() {
        String constraints = "No production writes; no secrets; only paths explicitly listed per package.";
        var validated = ParentPlanPolicy.canonicalizeAndValidatePlan(plan(validGraph(), constraints), input(), List.of(JAVA, FRONTEND, TEST));
        assertEquals(constraints, validated.sharedConstraints());
        assertEquals(constraints, ParentPlanPolicy.canonicalizeAndValidatePlan(
                ParentPlanPolicy.canonicalPlanJson(validated), input(), List.of(JAVA, FRONTEND, TEST)).sharedConstraints());
        assertDoesNotThrow(() -> ParentPlanPolicy.validateInstructionBounds(constraints,
                List.of("Implement bounded helper", "Verify bounded helper")));
    }

    @Test void enforcesComposedChildInstructionBoundary() {
        assertDoesNotThrow(() -> ParentPlanPolicy.validateInstructionBounds("N".repeat(4_000),
                List.of("a".repeat(7_999), "b".repeat(7_999))));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInstructionBounds("N".repeat(4_000),
                List.of("a".repeat(8_000), "b".repeat(1))));
        assertDoesNotThrow(() -> ParentPlanPolicy.validateInstructionBounds("X",
                List.of("a".repeat(11_998), "b")));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInstructionBounds("X",
                List.of("a".repeat(11_999), "b")));
        assertDoesNotThrow(() -> ParentPlanPolicy.validateInstructionBounds("No production writes.",
                List.of("bounded change", "verify bounded change")));
    }

    @Test void enforcesFivePackageAggregateComposedInstructionCeiling() {
        var fiveAtCeiling = List.of("a".repeat(7_999), "b".repeat(7_999), "c".repeat(7_999),
                "d".repeat(7_999), "e".repeat(7_999));
        assertDoesNotThrow(() -> ParentPlanPolicy.validateInstructionBounds("N".repeat(4_000), fiveAtCeiling));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInstructionBounds("N".repeat(4_000),
                List.of("a".repeat(7_999), "b".repeat(7_999), "c".repeat(7_999),
                        "d".repeat(7_999), "e".repeat(7_999), "f")));
    }

    @Test void canonicalizationRejectsChildInstructionOverComposedLimit() {
        var oversized = new ArrayList<>(validGraph());
        var first = new LinkedHashMap<>(oversized.get(0));
        first.put("instruction", "x".repeat(8_000));
        oversized.set(0, first);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(oversized, "N".repeat(4_000)), input(), List.of(JAVA, FRONTEND, TEST)));
    }

    @Test void rejectsDuplicateIdentityUnknownSelfDuplicateAndForwardDependencies() {
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("dup", "java", JAVA, List.of()), pkg("dup", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA, FRONTEND)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("a", "java", JAVA, List.of("missing")), pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA, FRONTEND)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("a", "java", JAVA, List.of("a")), pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA, FRONTEND)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("a", "java", JAVA, List.of()), pkg("b", "frontend", FRONTEND, List.of("a", "a")))), input(), List.of(JAVA, FRONTEND)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("a", "java", JAVA, List.of("b")), pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA, FRONTEND)));
    }

    @Test void rejectsUnsupportedRoleAndUnauthorizedOrUndeclaredRepositoryPaths() {
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("a", "system-architect", JAVA, List.of()), pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA, FRONTEND)));
        String forbidden = "backend/src/main/java/com/architecturalthinking/mediaos/control/ControlAutonomousService.java";
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(withSourceInput(pkg("a", "java", forbidden, List.of()), JAVA), pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(forbidden, FRONTEND, JAVA)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(pkg("a", "java", JAVA, List.of()), pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA)));
    }

    @Test void validatesInputLimitsAndRequiredImmutableEnvelope() {
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(null));
        var base = input();
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(new ParentPlanPolicy.Input(
                base.parentId(), " ", base.actorId(), base.auditId(), base.approvalId(), BASE, CATALOG_SHA, LIMITS, 3, 11, 5_000_000, base.parentReservedAllocation())));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(new ParentPlanPolicy.Input(
                base.parentId(), base.instruction(), "", base.auditId(), base.approvalId(), BASE, CATALOG_SHA, LIMITS, 3, 11, 5_000_000, base.parentReservedAllocation())));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(new ParentPlanPolicy.Input(
                base.parentId(), "x".repeat(48_001), base.actorId(), base.auditId(), base.approvalId(), BASE, CATALOG_SHA, LIMITS, 3, 11, 5_000_000, base.parentReservedAllocation())));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(new ParentPlanPolicy.Input(
                base.parentId(), "ghp_" + "A".repeat(24), base.actorId(), base.auditId(), base.approvalId(), BASE, CATALOG_SHA, LIMITS, 3, 11, 5_000_000, base.parentReservedAllocation())));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(new ParentPlanPolicy.Input(
                base.parentId(), base.instruction(), base.actorId(), base.auditId(), base.approvalId(), "bad-base", CATALOG_SHA, LIMITS, 3, 11, 5_000_000, base.parentReservedAllocation())));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateInput(new ParentPlanPolicy.Input(
                base.parentId(), base.instruction(), base.actorId(), base.auditId(), base.approvalId(), BASE, "bad-digest", LIMITS, 3, 11, 5_000_000, base.parentReservedAllocation())));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateLimits(new ParentPlanPolicy.ExecutionLimits(6, 9, 2, 24, 12_000_000)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateLimits(new ParentPlanPolicy.ExecutionLimits(6, 8, 2, 24, Long.MAX_VALUE)));
    }

    @Test void rejectsNegativeInvalidAndOverCeilingChildAllocations() {
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(
                plan(List.of(Map.of("key", "a", "instruction", "a", "role", "java", "paths", List.of(JAVA), "sourceInputs", List.of(JAVA), "dependsOn", List.of(), "maxCalls", -1, "maxMicros", 1),
                        pkg("b", "frontend", FRONTEND, List.of()))), input(), List.of(JAVA, FRONTEND)));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateChildAllocation(new ParentPlanPolicy.Allocation(2, 1), LIMITS));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateChildAllocation(new ParentPlanPolicy.Allocation(3, 0), LIMITS));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.validateChildAllocation(new ParentPlanPolicy.Allocation(3, 12_000_001), LIMITS));
    }

    @Test void rejectsParentCallAndFinancialOverAllocationAndArithmeticOverflow() {
        var allocations = List.of(new ParentPlanPolicy.Allocation(3, 1_000_000), new ParentPlanPolicy.Allocation(3, 1_000_000));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyAllocation(allocations, new ParentPlanPolicy.Allocation(7, 3_000_000), 2, 1_000_000));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyAllocation(allocations, new ParentPlanPolicy.Allocation(8, 1_500_000), 2, 0));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyAllocation(
                List.of(new ParentPlanPolicy.Allocation(Integer.MAX_VALUE, 1), new ParentPlanPolicy.Allocation(1, 1)),
                new ParentPlanPolicy.Allocation(Integer.MAX_VALUE, 10), 0, 0));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyAllocation(
                List.of(new ParentPlanPolicy.Allocation(1, Long.MAX_VALUE), new ParentPlanPolicy.Allocation(1, 1)),
                new ParentPlanPolicy.Allocation(3, Long.MAX_VALUE), 0, 0));
    }

    @Test void rejectsInvalidImmutableBindingAndPlanDigestMismatch() {
        var valid = new ParentPlanPolicy.Binding(input().parentId(), input().actorId(), input().auditId(), input().approvalId(),
                ParentPlanPolicy.instructionSha(input().instruction()), BASE, CATALOG_SHA, CATALOG_SHA, ParentPlanPolicy.instructionSha("plan"));
        String policyJson = "{\"v\":1}";
        String canonicalPlan = "{\"plan\":1}";
        var digestBound = new ParentPlanPolicy.Binding(valid.parentId(), valid.actorId(), valid.auditId(), valid.approvalId(),
                valid.instructionSha(), valid.baseCommit(), valid.catalogSha(), ParentPlanPolicy.digest(policyJson), ParentPlanPolicy.digest(canonicalPlan));
        ParentPlanPolicy.verifyBinding(digestBound, digestBound, input().instruction(), policyJson, canonicalPlan);
        var mismatched = new ParentPlanPolicy.Binding(valid.parentId(), valid.actorId(), valid.auditId(), valid.approvalId(),
                valid.instructionSha(), valid.baseCommit(), valid.catalogSha(), valid.policySha(), ParentPlanPolicy.instructionSha("different-plan"));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyBinding(digestBound, mismatched, input().instruction(), policyJson, canonicalPlan));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyBinding(new ParentPlanPolicy.Binding(
                valid.parentId(), valid.actorId(), valid.auditId(), valid.approvalId(), "bad", BASE, CATALOG_SHA,
                ParentPlanPolicy.digest(policyJson), ParentPlanPolicy.digest(canonicalPlan)), digestBound, input().instruction(), policyJson, canonicalPlan));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyBinding(digestBound, digestBound, input().instruction(), policyJson, "tampered"));
        var wrongInstruction = plan(validGraph()).replace(ParentPlanPolicy.instructionSha(input().instruction()), ParentPlanPolicy.instructionSha("other instruction"));
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.canonicalizeAndValidatePlan(wrongInstruction, input(), List.of(JAVA, FRONTEND, TEST)));
    }

    @Test void validatesOnlyCompleteMatchingParentChildLineage() {
        var pkg = ParentPlanPolicy.canonicalizeAndValidatePlan(plan(validGraph()), input(), List.of(JAVA, FRONTEND, TEST)).packages().get(0);
        var bind = new ParentPlanPolicy.Binding(input().parentId(), input().actorId(), input().auditId(), input().approvalId(),
                ParentPlanPolicy.instructionSha(input().instruction()), BASE, CATALOG_SHA, CATALOG_SHA, ParentPlanPolicy.instructionSha("plan"));
        var good = new ParentPlanPolicy.Lineage(bind.parentId(), bind.actorId(), UUID.randomUUID(), pkg.key(), pkg.role(), pkg.dependsOn(), BASE,
                CATALOG_SHA, bind.planSha(), CATALOG_SHA, CATALOG_SHA, CATALOG_SHA, CATALOG_SHA, true);
        ParentPlanPolicy.verifyLineage(good, bind, pkg);
        var wrongParent = new ParentPlanPolicy.Lineage(UUID.randomUUID(), good.actorId(), good.childRunId(), good.packageKey(), good.role(), good.dependencyKeys(), BASE,
                CATALOG_SHA, bind.planSha(), CATALOG_SHA, CATALOG_SHA, CATALOG_SHA, CATALOG_SHA, true);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyLineage(wrongParent, bind, pkg));
        var incomplete = new ParentPlanPolicy.Lineage(good.parentId(), good.actorId(), good.childRunId(), good.packageKey(), good.role(), good.dependencyKeys(), BASE,
                CATALOG_SHA, bind.planSha(), CATALOG_SHA, CATALOG_SHA, CATALOG_SHA, CATALOG_SHA, false);
        assertThrows(IllegalArgumentException.class, () -> ParentPlanPolicy.verifyLineage(incomplete, bind, pkg));
    }
}
