package com.architecturalthinking.mediaos.system;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Exact worker routes and the credential scope that each one needs. Unknown routes have no scope. */
public record WorkloadRoute(String scope, UUID jobId) {
    private static final String CONTROL_CODE = "/api/v1/worker/control-code/";
    private static final String VERIFICATION = "/api/v1/worker/verification/";
    private static final String CPU_RENDERS = "/api/v1/remotion/renders/worker/";
    private static final String REMOTION_GPU = "/api/v1/remotion/gpu-renders/";
    private static final String SPLINE_GPU = "/api/v1/spline/gpu-renders/";

    private static final Set<String> CPU_QUEUE_OPERATIONS = Set.of("claim", "factory-capability");
    private static final Map<String, String> CPU_RENDER_METHODS = cpuRenderMethods();
    private static final Map<String, String> GPU_METHODS =
            Map.of("/work", "GET", "/start", "POST", "/fail", "POST", "/complete", "PUT");

    /** Resolves the scope of a path without checking the HTTP method. */
    public static WorkloadRoute resolve(String path) {
        return path == null ? null : route(null, path);
    }

    public static WorkloadRoute resolve(String method, String path) {
        return method == null || path == null ? null : route(method, path);
    }

    private static WorkloadRoute route(String method, String path) {
        if (path.startsWith(CONTROL_CODE))
            return claimOrComplete(method, path.substring(CONTROL_CODE.length()), "CONTROL_CODE");
        if (path.startsWith(VERIFICATION))
            return claimOrComplete(method, path.substring(VERIFICATION.length()), "VERIFICATION");
        if (path.startsWith(CPU_RENDERS))
            return cpuRender(method, path.substring(CPU_RENDERS.length()));
        if (path.startsWith(REMOTION_GPU))
            return gpu(method, path.substring(REMOTION_GPU.length()), "REMOTION_GPU");
        if (path.startsWith(SPLINE_GPU))
            return gpu(method, path.substring(SPLINE_GPU.length()), "SPLINE_GPU");
        return plainWorker(path);
    }

    private static WorkloadRoute plainWorker(String path) {
        if (path.startsWith("/api/v1/worker/spline/snapshot/")) return new WorkloadRoute("SPLINE_SNAPSHOT", null);
        if (path.startsWith("/api/v1/worker/spline-shot/")) return new WorkloadRoute("SPLINE_SHOT", null);
        if (path.startsWith("/api/v1/worker/spline/")) return new WorkloadRoute("SPLINE", null);
        return path.equals("/api/v1/worker/runner/heartbeat") ? new WorkloadRoute("RUNNER", null) : null;
    }

    /** {@code POST claim} or {@code POST {runId}/complete}. */
    private static WorkloadRoute claimOrComplete(String method, String operation, String scope) {
        int separator = operation.indexOf('/');
        boolean known = operation.equals("claim")
                || separator > 0 && operation.substring(separator).equals("/complete")
                && isCanonicalUuid(operation.substring(0, separator));
        return known && allows(method, "POST") ? new WorkloadRoute(scope, null) : null;
    }

    private static WorkloadRoute cpuRender(String method, String remainder) {
        WorkloadRoute cpu = new WorkloadRoute("REMOTION_CPU", null);
        if (CPU_QUEUE_OPERATIONS.contains(remainder)) return allows(method, "POST") ? cpu : null;
        int separator = remainder.indexOf('/');
        if (separator < 1 || uuid(remainder.substring(0, separator)) == null) return null;
        String requiredMethod = cpuRenderMethod(remainder.substring(separator));
        return requiredMethod != null && allows(method, requiredMethod) ? cpu : null;
    }

    private static String cpuRenderMethod(String operation) {
        boolean approvedSource = isSource(operation, "/factory-source/")
                || isSource(operation, "/ep002-master-source/");
        return approvedSource ? "GET" : CPU_RENDER_METHODS.get(operation);
    }

    private static WorkloadRoute gpu(String method, String remainder, String scope) {
        int separator = remainder.indexOf('/');
        if (separator < 1) return null;
        String requiredMethod = GPU_METHODS.get(remainder.substring(separator));
        UUID job = uuid(remainder.substring(0, separator));
        return job != null && requiredMethod != null && allows(method, requiredMethod)
                ? new WorkloadRoute(scope, job) : null;
    }

    /**
     * Every readable media operation is listed by episode and SHOT range. New SHOTs use the shared
     * {@code factory-selected-voice} and {@code factory-source} operations and need no entry here.
     */
    private static Map<String, String> cpuRenderMethods() {
        Map<String, String> methods = new HashMap<>(Map.of(
                "/progress", "POST", "/fail", "POST", "/complete", "PUT",
                "/ep002-selected-voice", "GET", "/factory-selected-voice", "GET"));
        readable(methods, "ep004", 1, 15, "selected-voice");
        readable(methods, "ep004", 3, 15, "previous-video");
        readable(methods, "ep005", 1, 12, "selected-voice");
        readable(methods, "ep005", 2, 12, "previous-video");
        readable(methods, "ep006", 1, 1, "selected-voice");
        readable(methods, "ep007", 1, 6, "selected-voice");
        readable(methods, "ep007", 2, 6, "previous-video");
        readable(methods, "ep0072", 1, 4, "selected-voice");
        readable(methods, "ep0072", 2, 4, "previous-video");
        return Map.copyOf(methods);
    }

    private static void readable(Map<String, String> methods, String episode, int first, int last, String media) {
        for (int shot = first; shot <= last; shot++)
            methods.put("/%s-shot%02d-%s".formatted(episode, shot, media), "GET");
    }

    private static boolean allows(String method, String required) {
        return method == null || required.equals(method);
    }

    private static boolean isSource(String operation, String prefix) {
        return operation.startsWith(prefix) && isCanonicalUuid(operation.substring(prefix.length()));
    }

    private static boolean isCanonicalUuid(String value) {
        UUID parsed = uuid(value);
        return parsed != null && parsed.toString().equalsIgnoreCase(value);
    }

    private static UUID uuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
