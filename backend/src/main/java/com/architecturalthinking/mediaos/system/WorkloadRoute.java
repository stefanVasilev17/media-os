package com.architecturalthinking.mediaos.system;

import java.util.List;
import java.util.UUID;

public record WorkloadRoute(String scope, UUID jobId) {
    private static final String AGENT_RESULT_PREFIX = "/api/v1/worker/agent-results/";
    private static final String AGENT_RESULT_SUFFIX = "/wake-up";
    private static final String AGENT_WORK_PREFIX = "/api/v1/worker/agent-tasks/";
    private static final String AGENT_WORK_SUFFIX = "/work";

    public static WorkloadRoute resolve(String path) {
        if (path == null) return null;
        if (path.startsWith(AGENT_WORK_PREFIX)) {
            UUID id = agentWorkRequestId(path);
            return id == null ? null : new WorkloadRoute("AGENT_WORK", id);
        }
        if (path.startsWith(AGENT_RESULT_PREFIX))
            return agentResultRequestId(path) != null ? new WorkloadRoute("AGENT_RESULT", null) : null;
        if (path.startsWith("/api/v1/worker/spline/snapshot/"))
            return new WorkloadRoute("SPLINE_SNAPSHOT", null);
        if (path.startsWith("/api/v1/worker/spline-shot/"))
            return new WorkloadRoute("SPLINE_SHOT", null);
        if (path.startsWith("/api/v1/worker/spline/"))
            return new WorkloadRoute("SPLINE", null);
        if (path.equals("/api/v1/worker/runner/heartbeat"))
            return new WorkloadRoute("RUNNER", null);
        if (path.startsWith("/api/v1/remotion/renders/worker/"))
            return remotionCpuRoute(path);
        if (path.startsWith("/api/v1/remotion/gpu-renders/"))
            return gpu(path, "/api/v1/remotion/gpu-renders/", "REMOTION_GPU");
        if (path.startsWith("/api/v1/spline/gpu-renders/"))
            return gpu(path, "/api/v1/spline/gpu-renders/", "SPLINE_GPU");
        return null;
    }

    public static WorkloadRoute resolve(String method, String path) {
        if (method == null || path == null) return null;
        if (path.startsWith(AGENT_WORK_PREFIX)) {
            boolean allowed = ("GET".equals(method) && path.endsWith(AGENT_WORK_SUFFIX))
                    || ("POST".equals(method) && (path.endsWith("/claim") || path.endsWith("/result-authorization")));
            return allowed ? resolve(path) : null;
        }
        if (path.startsWith(AGENT_RESULT_PREFIX))
            return "POST".equals(method) ? resolve(path) : null;

        if (path.startsWith("/api/v1/remotion/renders/worker/")) {
            String part = path.substring("/api/v1/remotion/renders/worker/".length());
            if (part.equals("claim") || part.equals("factory-capability"))
                return "POST".equals(method) ? new WorkloadRoute("REMOTION_CPU", null) : null;
            int separator = part.indexOf('/');
            if (separator < 1) return null;
            try {
                UUID.fromString(part.substring(0, separator));
            } catch (IllegalArgumentException invalid) {
                return null;
            }
            String operation = part.substring(separator);
            boolean allowed = ("POST".equals(method) && (operation.equals("/progress") || operation.equals("/fail")))
                    || ("PUT".equals(method) && operation.equals("/complete"))
                    || ("GET".equals(method) && (operation.equals("/ep002-selected-voice")
                        || operation.equals("/factory-selected-voice")
                        || factorySourceOperation(operation)));
            return allowed ? new WorkloadRoute("REMOTION_CPU", null) : null;
        }

        WorkloadRoute route = resolve(path);
        if (route == null) return null;
        if ("REMOTION_GPU".equals(route.scope()) || "SPLINE_GPU".equals(route.scope())) {
            String operation = path.substring(path.lastIndexOf('/'));
            if ("/work".equals(operation) && "GET".equals(method))
                return route;
            if (("/start".equals(operation) || "/fail".equals(operation)) && "POST".equals(method))
                return route;
            if ("/complete".equals(operation) && "PUT".equals(method))
                return route;
            return null;
        }
        return route;
    }

    /** Exact signal-only route; the service-scoped credential cannot access other worker operations. */
    public static UUID agentResultRequestId(String path) {
        return exactUuid(path, AGENT_RESULT_PREFIX, AGENT_RESULT_SUFFIX);
    }

    public static UUID agentWorkRequestId(String path) {
        if (path == null) return null;
        for (String suffix : List.of(AGENT_WORK_SUFFIX, "/claim", "/result-authorization")) {
            UUID id = exactUuid(path, AGENT_WORK_PREFIX, suffix);
            if (id != null) return id;
        }
        return null;
    }

    private static UUID exactUuid(String path, String prefix, String suffix) {
        if (path == null || path.length() != prefix.length() + 36 + suffix.length()
                || !path.startsWith(prefix) || !path.endsWith(suffix)) return null;
        String raw = path.substring(prefix.length(), path.length() - suffix.length());
        try {
            UUID id = UUID.fromString(raw);
            return id.toString().equalsIgnoreCase(raw) ? id : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    private static WorkloadRoute remotionCpuRoute(String path) {
        String remainder = path.substring("/api/v1/remotion/renders/worker/".length());
        if ("claim".equals(remainder) || "factory-capability".equals(remainder))
            return new WorkloadRoute("REMOTION_CPU", null);
        int separator = remainder.indexOf('/');
        if (separator < 1) return null;
        try {
            UUID.fromString(remainder.substring(0, separator));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
        String operation = remainder.substring(separator);
        if (!List.of("/progress", "/complete", "/fail", "/ep002-selected-voice",
                "/factory-selected-voice").contains(operation) && !factorySourceOperation(operation))
            return null;
        return new WorkloadRoute("REMOTION_CPU", null);
    }

    private static boolean factorySourceOperation(String operation) {
        if (!operation.startsWith("/factory-source/")) return false;
        String sourceId = operation.substring("/factory-source/".length());
        try {
            return UUID.fromString(sourceId).toString().equalsIgnoreCase(sourceId);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    private static WorkloadRoute gpu(String path, String prefix, String scope) {
        String remainder = path.substring(prefix.length());
        int separator = remainder.indexOf('/');
        if (separator <= 0 || !List.of("/work", "/start", "/complete", "/fail")
                .contains(remainder.substring(separator))) return null;
        try {
            return new WorkloadRoute(scope, UUID.fromString(remainder.substring(0, separator)));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }
}
