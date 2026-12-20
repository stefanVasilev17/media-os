package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Pure validation for the C2 parent-plan data contract; never executes or persists work. */
final class ParentPlanPolicy {
    static final int MAX_INSTRUCTION_CODE_POINTS = 48_000;
    static final int MAX_INSTRUCTION_UTF8_BYTES = 192_000;
    static final int MAX_PACKAGES = 5;
    static final int MAX_DAG_DEPTH = 6;
    static final int MAX_TOTAL_CALLS = 24;
    static final long MAX_TOTAL_MICROS = 12_000_000L;
    static final int MAX_CHILD_CALLS = 8;
    static final int MIN_CHILD_CALLS = 3;
    static final int MAX_PACKAGE_INSTRUCTION_CHARS = 12_000;
    static final int MAX_SHARED_CONSTRAINT_CHARS = 4_000;
    static final int MAX_AGGREGATE_COMPOSED_INSTRUCTION_CHARS = 60_000;

    record ExecutionLimits(int maxChildren, int childCallLimit, int planningReviewCalls,
                           int maxCalls, long maxMicros) {}
    record Input(UUID parentId, String instruction, String actorId, UUID auditId, UUID approvalId,
                 String baseCommit, String catalogSha, ExecutionLimits configuredLimits,
                 int authorizedMaxChildren, int authorizedMaxCalls, long authorizedMaxMicros,
                 Allocation parentReservedAllocation) {}
    record Allocation(int maxCalls, long maxMicros) {}
    record Package(String key, String instruction, String role, List<String> paths,
                   List<String> sourceInputs, List<String> dependsOn, Allocation allocation) {}
    record Plan(int schemaVersion, String parentInstructionSha, String baseCommit, String catalogSha,
                String sharedConstraints, List<Package> packages) {}
    record Binding(UUID parentId, String actorId, UUID auditId, UUID approvalId,
                   String instructionSha, String baseCommit, String catalogSha,
                   String policySha, String planSha) {}
    /** A C2 lineage reference, not a candidate-assembly or handoff-execution object. */
    record Lineage(UUID parentId, String actorId, UUID childRunId, String packageKey,
                   String role, List<String> dependencyKeys, String baseCommit, String catalogSha, String planSha,
                   String requestSha, String resultSha, String handoffSha, String sourceLineageSha,
                   boolean completeForParent) {}

    private static final Set<String> PACKAGE_ROLES = ControlAutonomousPolicy.SPECIALISTS;
    // Existing proposal roles that produce implementation work; test is verification-only.
    private static final Set<String> IMPLEMENTATION_ROLES = Set.of("java", "frontend", "devops", "remotion-engineering");
    private static final Set<String> PLAN_FIELDS = Set.of("schemaVersion", "parentInstructionSha", "baseCommit", "catalogSha", "sharedConstraints", "packages");
    private static final Set<String> PACKAGE_FIELDS = Set.of("key", "instruction", "role", "paths", "sourceInputs", "dependsOn", "maxCalls", "maxMicros");
    private ParentPlanPolicy() {}

    static Input validateInput(Input in) {
        return validateInput(in, false);
    }

    private static Input validateInput(Input in, boolean persistedRead) {
        if (in == null || in.parentId() == null || in.auditId() == null || in.approvalId() == null
                || in.actorId() == null || in.actorId().isBlank() || in.actorId().length() > 200
                || in.instruction() == null || in.instruction().isBlank()
                || in.instruction().codePointCount(0, in.instruction().length()) > MAX_INSTRUCTION_CODE_POINTS
                || in.instruction().getBytes(StandardCharsets.UTF_8).length > MAX_INSTRUCTION_UTF8_BYTES
                || ControlAutonomousService.containsCredential(in.instruction())
                || in.baseCommit() == null || !in.baseCommit().matches("[0-9a-f]{40}")
                || !sha(in.catalogSha()) || in.configuredLimits() == null) {
            throw invalid("Invalid parent input or immutable identity binding");
        }
        validateLimits(in.configuredLimits());
        if (in.authorizedMaxChildren() < 2 || in.authorizedMaxChildren() > in.configuredLimits().maxChildren()
                || in.authorizedMaxCalls() < minimumCalls(in.authorizedMaxChildren(), in.configuredLimits().planningReviewCalls())
                || in.authorizedMaxCalls() > in.configuredLimits().maxCalls()
                || in.authorizedMaxMicros() < 1 || in.authorizedMaxMicros() > in.configuredLimits().maxMicros()
                || (!persistedRead && in.parentReservedAllocation() == null)
                || (in.parentReservedAllocation() != null
                    && (in.parentReservedAllocation().maxCalls() < in.configuredLimits().planningReviewCalls()
                        || in.parentReservedAllocation().maxCalls() > in.authorizedMaxCalls()
                        || in.parentReservedAllocation().maxMicros() < (persistedRead ? 0 : 1)
                        || in.parentReservedAllocation().maxMicros() > in.authorizedMaxMicros()))) {
            throw invalid("Authorized parent envelope exceeds configured execution limits");
        }
        return in;
    }

    static void validateLimits(ExecutionLimits limits) {
        if (limits == null || limits.maxChildren() < 2 || limits.maxChildren() > MAX_PACKAGES
                || limits.childCallLimit() < MIN_CHILD_CALLS || limits.childCallLimit() > MAX_CHILD_CALLS
                || limits.planningReviewCalls() < 2 || limits.planningReviewCalls() > 6
                || limits.maxCalls() < minimumCalls(limits.maxChildren(), limits.planningReviewCalls())
                || limits.maxCalls() > MAX_TOTAL_CALLS || limits.maxMicros() < 1 || limits.maxMicros() > MAX_TOTAL_MICROS) {
            throw invalid("Invalid configured parent execution limits");
        }
    }

    static Plan canonicalizeAndValidatePlan(String json, Input input, Collection<String> declaredCatalog) {
        return validatePlan(json, input, declaredCatalog, false);
    }

    // Read-only: unknown legacy parent micros remain unknown. Validate known child allocations
    // against the envelope; this path cannot bind an execution authorization.
    static Plan validatePersistedPlanForRead(String json, Input input, Collection<String> declaredCatalog) {
        return validatePlan(json, input, declaredCatalog, true);
    }

    private static Plan validatePlan(String json, Input input, Collection<String> declaredCatalog,
                                     boolean persistedRead) {
        validateInput(input, persistedRead);
        if (json == null || json.getBytes(StandardCharsets.UTF_8).length > 192_000) throw invalid("Invalid bounded parent plan");
        final JsonNode root;
        try { root = ControlAutonomousPolicy.JSON.readTree(json); }
        catch (Exception ex) { throw invalid("Malformed parent plan"); }
        if (root == null || !root.isObject() || !fields(root, PLAN_FIELDS)
                || root.path("schemaVersion").asInt(-1) != 1
                || !inputSha(root.path("parentInstructionSha").asText(null), input.instruction())
                || !input.baseCommit().equals(root.path("baseCommit").asText(null))
                || !input.catalogSha().equals(root.path("catalogSha").asText(null))
                || !root.path("sharedConstraints").isTextual() || root.path("sharedConstraints").asText().isBlank()
                || root.path("sharedConstraints").asText().length() > MAX_SHARED_CONSTRAINT_CHARS
                || ControlAutonomousService.containsCredential(root.path("sharedConstraints").asText())
                || !root.path("packages").isArray()) throw invalid("Parent plan binding or schema is invalid");
        var rawPackages = root.path("packages");
        if (rawPackages.size() < 2 || rawPackages.size() > Math.min(input.authorizedMaxChildren(), MAX_PACKAGES)) throw invalid("Invalid parent package count");
        Set<String> catalog = declaredCatalog == null ? Set.of() : Set.copyOf(declaredCatalog);
        var packages = new ArrayList<Package>();
        var byKey = new LinkedHashMap<String, Package>();
        for (JsonNode n : rawPackages) {
            if (!n.isObject() || !fields(n, PACKAGE_FIELDS)) throw invalid("Invalid parent package schema");
            String key = n.path("key").asText(null), instruction = n.path("instruction").asText(null);
            String role = n.path("role").asText(null);
            if (key == null || !key.matches("[a-z][a-z0-9-]{0,63}") || byKey.containsKey(key)
                    || instruction == null || instruction.isBlank() || instruction.length() > MAX_PACKAGE_INSTRUCTION_CHARS
                    || ControlAutonomousService.containsCredential(instruction)
                    || !PACKAGE_ROLES.contains(role) || !ControlGitHubScope.canPropose(role)
                    || !n.path("paths").isArray() || n.path("paths").isEmpty() || n.path("paths").size() > 3
                    || !n.path("sourceInputs").isArray() || n.path("sourceInputs").size() > 3
                    || !n.path("dependsOn").isArray() || n.path("dependsOn").size() > MAX_PACKAGES) {
                throw invalid("Invalid package identity, instruction, role, or fields");
            }
            var paths = new ArrayList<String>();
            for (JsonNode p : n.path("paths")) {
                if (!p.isTextual() || !catalog.contains(p.asText()) || !ControlGitHubScope.allowedPath(role, p.asText()) || paths.contains(p.asText()))
                    throw invalid("Undeclared or unauthorized repository path");
                paths.add(p.asText());
            }
            var sourceInputs = new ArrayList<String>();
            for (JsonNode source : n.path("sourceInputs")) {
                if (!source.isTextual() || !catalog.contains(source.asText())
                        || !ControlGitHubScope.readablePath(source.asText()) || sourceInputs.contains(source.asText()))
                    throw invalid("Undeclared, unreadable, or duplicate source input");
                sourceInputs.add(source.asText());
            }
            var deps = new ArrayList<String>();
            for (JsonNode d : n.path("dependsOn")) {
                if (!d.isTextual() || deps.contains(d.asText())) throw invalid("Duplicate or malformed dependency edge");
                deps.add(d.asText());
            }
            if (!n.path("maxCalls").isIntegralNumber() || !n.path("maxCalls").canConvertToInt()
                    || !n.path("maxMicros").isIntegralNumber() || !n.path("maxMicros").canConvertToLong()) throw invalid("Invalid child allocation values");
            var allocation = new Allocation(n.path("maxCalls").asInt(), n.path("maxMicros").asLong());
            validateChildAllocation(allocation, input.configuredLimits());
            var pkg = new Package(key, instruction, role, List.copyOf(paths), List.copyOf(sourceInputs), List.copyOf(deps), allocation);
            packages.add(pkg);
            byKey.put(key, pkg);
        }
        for (int i = 0; i < packages.size(); i++) {
            Package pkg = packages.get(i);
            for (String dep : pkg.dependsOn()) {
                if (dep.equals(pkg.key())) throw invalid("Self-dependency is not allowed");
                Package prerequisite = byKey.get(dep);
                if (prerequisite == null) throw invalid("Unknown dependency package");
                if (packages.indexOf(prerequisite) >= i) throw invalid("Dependencies must precede dependent packages");
            }
        }
        if (packages.stream().noneMatch(pkg -> IMPLEMENTATION_ROLES.contains(pkg.role())))
            throw invalid("Parent plan has no implementation package");
        List<Package> ordered = topologicalOrder(packages);
        Allocation parent = input.parentReservedAllocation();
        verifyAllocation(ordered.stream().map(Package::allocation).toList(),
                new Allocation(input.authorizedMaxCalls(), input.authorizedMaxMicros()),
                parent == null ? input.configuredLimits().planningReviewCalls() : parent.maxCalls(),
                parent == null ? 0 : parent.maxMicros()); // For legacy reads, sum only known child micros.
        Plan validated = new Plan(1, root.path("parentInstructionSha").asText(),
                input.baseCommit(), input.catalogSha(), root.path("sharedConstraints").asText(), ordered);
        validateInstructionBounds(validated.sharedConstraints(),
                validated.packages().stream().map(Package::instruction).toList());
        String canonical = canonicalPlanJson(validated);
        if (canonical.length() > MAX_INSTRUCTION_CODE_POINTS
                || canonical.getBytes(StandardCharsets.UTF_8).length > MAX_INSTRUCTION_UTF8_BYTES)
            throw invalid("Canonical parent plan exceeds persisted character or byte bound");
        return validated;
    }

    /**
     * Bounds each child prompt as the verbatim shared restriction block, one newline separator,
     * and its package instruction. The aggregate is a deterministic character bound, not a
     * provider-token or financial authorization limit.
     */
    static void validateInstructionBounds(String sharedConstraints, List<String> childInstructions) {
        if (sharedConstraints == null || sharedConstraints.isBlank()
                || sharedConstraints.length() > MAX_SHARED_CONSTRAINT_CHARS
                || childInstructions == null || childInstructions.size() < 2
                || childInstructions.size() > MAX_PACKAGES) {
            throw invalid("Invalid inherited constraints or child instruction count");
        }
        long aggregateChars = 0;
        for (String instruction : childInstructions) {
            if (instruction == null || instruction.isBlank()) throw invalid("Missing child instruction");
            long composedChars;
            try {
                composedChars = Math.addExact(Math.addExact((long) sharedConstraints.length(), 1L),
                        (long) instruction.length());
                aggregateChars = Math.addExact(aggregateChars, composedChars);
            } catch (ArithmeticException ex) {
                throw invalid("Composed child instructions exceed character bounds");
            }
            if (composedChars > MAX_PACKAGE_INSTRUCTION_CHARS) {
                throw invalid("Composed child instruction exceeds character bound");
            }
        }
        if (aggregateChars > MAX_AGGREGATE_COMPOSED_INSTRUCTION_CHARS) {
            throw invalid("Aggregate composed child instructions exceed character bound");
        }
    }

    /** C1 canonical order is the declared ordinal order; dependencies must point earlier. */
    static List<Package> topologicalOrder(List<Package> packages) {
        if (packages == null || packages.size() < 2 || packages.size() > MAX_PACKAGES) throw invalid("Invalid package ordering");
        var positions = new LinkedHashMap<String, Integer>();
        boolean[] hasDependency = new boolean[packages.size()];
        boolean[] hasDependent = new boolean[packages.size()];
        for (int i = 0; i < packages.size(); i++) {
            Package pkg = packages.get(i);
            if (pkg == null || pkg.key() == null || !pkg.key().matches("[a-z][a-z0-9-]{0,63}")
                    || pkg.dependsOn() == null || positions.putIfAbsent(pkg.key(), i) != null)
                throw invalid("Duplicate or malformed package identity");
        }
        for (int i = 0; i < packages.size(); i++) {
            Package pkg = packages.get(i);
            var seen = new HashSet<String>();
            for (String dependency : pkg.dependsOn()) {
                Integer prerequisite = positions.get(dependency);
                if (dependency == null || !seen.add(dependency) || prerequisite == null || prerequisite == i)
                    throw invalid("Unknown, self, or duplicate dependency");
                if (prerequisite > i) throw invalid("Dependencies must precede dependent packages");
                hasDependency[i] = true;
                hasDependent[prerequisite] = true;
            }
        }
        for (int i = 0; i < packages.size(); i++) {
            if (!hasDependency[i] && !hasDependent[i]) throw invalid("Parent plan contains an orphan package");
        }
        validateDagDepth(packages);
        return List.copyOf(packages);
    }

    /** Validates longest dependency-chain length; roots may be multiple and independent. */
    static void validateDagDepth(List<Package> packages) {
        if (packages == null || packages.isEmpty()) throw invalid("Invalid package ordering");
        var positions = new HashMap<String, Integer>();
        int[] depth = new int[packages.size()];
        for (int i = 0; i < packages.size(); i++) {
            Package pkg = packages.get(i);
            if (pkg == null || pkg.key() == null || !pkg.key().matches("[a-z][a-z0-9-]{0,63}")
                    || pkg.dependsOn() == null || positions.putIfAbsent(pkg.key(), i) != null)
                throw invalid("Duplicate or malformed package identity");
            int currentDepth = 1;
            var seen = new HashSet<String>();
            for (String dependency : pkg.dependsOn()) {
                Integer prerequisite = positions.get(dependency);
                if (dependency == null || !seen.add(dependency) || prerequisite == null || prerequisite >= i)
                    throw invalid("Unknown, self, duplicate, or forward dependency");
                currentDepth = Math.max(currentDepth, depth[prerequisite] + 1);
            }
            depth[i] = currentDepth;
            if (currentDepth > MAX_DAG_DEPTH) throw invalid("Parent plan exceeds maximum dependency depth");
        }
    }

    static void validateChildAllocation(Allocation allocation, ExecutionLimits limits) {
        validateLimits(limits);
        if (allocation == null || allocation.maxCalls() < MIN_CHILD_CALLS || allocation.maxCalls() > limits.childCallLimit()
                || allocation.maxMicros() < 1 || allocation.maxMicros() > limits.maxMicros()
                || allocation.maxMicros() > ControlAutonomousService.maximumFor(allocation.maxCalls())) {
            throw invalid("Invalid child call or cost allocation");
        }
    }

    static void verifyAllocation(List<Allocation> children, Allocation parentEnvelope,
                                 int parentReservedCalls, long parentReservedMicros) {
        if (children == null || children.size() < 2 || children.size() > MAX_PACKAGES || parentEnvelope == null
                || parentEnvelope.maxCalls() < 1 || parentEnvelope.maxCalls() > MAX_TOTAL_CALLS
                || parentEnvelope.maxMicros() < 1 || parentEnvelope.maxMicros() > MAX_TOTAL_MICROS
                || parentReservedCalls < 0 || parentReservedMicros < 0) throw invalid("Invalid parent allocation envelope");
        int calls = parentReservedCalls;
        long micros = parentReservedMicros;
        try {
            for (Allocation child : children) {
                if (child == null || child.maxCalls() < 1 || child.maxMicros() < 1) throw invalid("Invalid child allocation");
                calls = Math.addExact(calls, child.maxCalls());
                micros = Math.addExact(micros, child.maxMicros());
            }
        } catch (ArithmeticException ex) { throw invalid("Parent allocation arithmetic overflow"); }
        if (calls > parentEnvelope.maxCalls() || micros > parentEnvelope.maxMicros()) throw invalid("Cumulative child allocation exceeds parent envelope");
    }

    static void verifyBinding(Binding actual, Binding approved, String instruction,
                              String canonicalPolicyJson, String canonicalPlanJson) {
        if (actual == null || approved == null || !validBinding(actual) || !validBinding(approved)
                || !actual.equals(approved) || instruction == null || canonicalPolicyJson == null || canonicalPlanJson == null
                || !actual.instructionSha().equals(instructionSha(instruction))
                || !actual.policySha().equals(sha256(canonicalPolicyJson))
                || !actual.planSha().equals(sha256(canonicalPlanJson)))
            throw invalid("Immutable parent authorization binding or digest mismatch");
    }

    static void verifyLineage(Lineage lineage, Binding binding, Package pkg) {
        if (lineage == null || binding == null || pkg == null || !validBinding(binding)
                || lineage.parentId() == null || !lineage.parentId().equals(binding.parentId())
                || !Objects.equals(lineage.actorId(), binding.actorId())
                || lineage.childRunId() == null
                || !Objects.equals(lineage.packageKey(), pkg.key()) || !Objects.equals(lineage.role(), pkg.role())
                || !Objects.equals(lineage.dependencyKeys(), pkg.dependsOn())
                || !Objects.equals(lineage.baseCommit(), binding.baseCommit())
                || !Objects.equals(lineage.catalogSha(), binding.catalogSha())
                || !Objects.equals(lineage.planSha(), binding.planSha()) || !sha(lineage.requestSha())
                || !sha(lineage.resultSha()) || !sha(lineage.handoffSha()) || !sha(lineage.sourceLineageSha())
                || !lineage.completeForParent()) throw invalid("Parent child lineage is incomplete or mismatched");
    }

    static String canonicalPlanJson(Plan plan) {
        if (plan == null) throw invalid("Missing canonical plan");
        var rows = new ArrayList<Map<String, Object>>();
        for (Package pkg : plan.packages()) {
            var row = new LinkedHashMap<String, Object>();
            row.put("key", pkg.key()); row.put("instruction", pkg.instruction()); row.put("role", pkg.role());
            row.put("paths", pkg.paths()); row.put("sourceInputs", pkg.sourceInputs()); row.put("dependsOn", pkg.dependsOn());
            row.put("maxCalls", pkg.allocation().maxCalls()); row.put("maxMicros", pkg.allocation().maxMicros());
            rows.add(row);
        }
        var root = new LinkedHashMap<String, Object>();
        root.put("schemaVersion", plan.schemaVersion()); root.put("parentInstructionSha", plan.parentInstructionSha());
        root.put("baseCommit", plan.baseCommit()); root.put("catalogSha", plan.catalogSha());
        root.put("sharedConstraints", plan.sharedConstraints()); root.put("packages", rows);
        try { return ControlAutonomousPolicy.JSON.writeValueAsString(root); }
        catch (Exception ex) { throw new IllegalStateException("Cannot serialize validated plan", ex); }
    }

    static String planSha(Plan plan) { return sha256(canonicalPlanJson(plan)); }
    static String instructionSha(String instruction) { return sha256(instruction); }
    static String digest(String canonicalText) {
        if (canonicalText == null) throw invalid("Missing digest input");
        return sha256(canonicalText);
    }

    private static boolean fields(JsonNode node, Set<String> expected) {
        if (node.size() != expected.size()) return false;
        var names = new HashSet<String>(); node.fieldNames().forEachRemaining(names::add);
        return names.equals(expected);
    }
    private static boolean inputSha(String value, String instruction) { return sha(value) && value.equals(instructionSha(instruction)); }
    private static boolean validBinding(Binding b) {
        return b.parentId() != null && b.actorId() != null && !b.actorId().isBlank() && b.auditId() != null && b.approvalId() != null
                && sha(b.instructionSha()) && b.baseCommit() != null && b.baseCommit().matches("[0-9a-f]{40}")
                && sha(b.catalogSha()) && sha(b.policySha()) && sha(b.planSha());
    }
    private static int minimumCalls(int children, int parentCalls) {
        try { return Math.addExact(Math.multiplyExact(children, MIN_CHILD_CALLS), parentCalls); }
        catch (ArithmeticException ex) { return Integer.MAX_VALUE; }
    }
    private static boolean sha(String value) { return value != null && value.matches("[0-9a-f]{64}"); }
    private static String sha256(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
}
