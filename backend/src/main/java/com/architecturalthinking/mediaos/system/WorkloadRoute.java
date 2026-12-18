package com.architecturalthinking.mediaos.system;

import java.util.List;
import java.util.UUID;

public record WorkloadRoute(String scope, UUID jobId) {
    public static WorkloadRoute resolve(String path) {
        if(path!=null&&path.startsWith("/api/v1/worker/control-code/"))return controlCodeRoute(null,path);
        if (path.startsWith("/api/v1/worker/verification/"))
            return verificationRoute(null,path);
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
        if(path.startsWith("/api/v1/worker/control-code/"))return controlCodeRoute(method,path);

        if (path.startsWith("/api/v1/worker/verification/"))
            return verificationRoute(method,path);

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
                        || operation.equals("/ep005-shot12-selected-voice")
                         || operation.equals("/ep005-shot12-previous-video")
                        || operation.equals("/ep005-shot11-selected-voice")
                         || operation.equals("/ep005-shot11-previous-video")
                        || operation.equals("/ep005-shot10-selected-voice")
                         || operation.equals("/ep005-shot10-previous-video")
                        || operation.equals("/ep005-shot09-selected-voice")
                         || operation.equals("/ep005-shot09-previous-video")
                        || operation.equals("/ep005-shot08-selected-voice")
                         || operation.equals("/ep005-shot08-previous-video")
                        || operation.equals("/ep005-shot07-selected-voice")
                         || operation.equals("/ep005-shot07-previous-video")
                        || operation.equals("/ep005-shot06-selected-voice")
                         || operation.equals("/ep005-shot06-previous-video")
                        || operation.equals("/ep005-shot05-selected-voice")
                         || operation.equals("/ep005-shot05-previous-video")
                        || operation.equals("/ep005-shot04-selected-voice")
                         || operation.equals("/ep005-shot04-previous-video")
                        || operation.equals("/ep005-shot03-selected-voice")
                         || operation.equals("/ep005-shot03-previous-video")
                         || operation.equals("/ep005-shot02-selected-voice")
                        || operation.equals("/ep005-shot02-previous-video")
                        || operation.equals("/ep006-shot01-selected-voice")
                        || operation.equals("/ep007-shot01-selected-voice")
                    || operation.equals("/ep0072-shot01-selected-voice")
                    || operation.equals("/ep0072-shot02-selected-voice")
                    || operation.equals("/ep0072-shot02-previous-video")
                    || operation.equals("/ep0072-shot03-selected-voice")
                    || operation.equals("/ep0072-shot03-previous-video")
                    || operation.equals("/ep0072-shot04-selected-voice")
                    || operation.equals("/ep0072-shot04-previous-video")
                         || operation.equals("/ep007-shot02-selected-voice")
                         || operation.equals("/ep007-shot02-previous-video")
                         || operation.equals("/ep007-shot03-selected-voice")
                         || operation.equals("/ep007-shot03-previous-video")
                          || operation.equals("/ep007-shot04-selected-voice")
                          || operation.equals("/ep007-shot04-previous-video")
                          || operation.equals("/ep007-shot05-selected-voice")
                          || operation.equals("/ep007-shot05-previous-video")
                          || operation.equals("/ep007-shot06-selected-voice")
                          || operation.equals("/ep007-shot06-previous-video")
                        || operation.equals("/ep005-shot01-selected-voice")
                        || operation.equals("/ep004-shot01-selected-voice")
                        || operation.equals("/ep004-shot02-selected-voice")
                         || operation.equals("/ep004-shot03-selected-voice")
                         || operation.equals("/ep004-shot03-previous-video")
                         || operation.equals("/ep004-shot04-selected-voice")
                         || operation.equals("/ep004-shot04-previous-video")
                         || operation.equals("/ep004-shot05-selected-voice")
                         || operation.equals("/ep004-shot05-previous-video")
                         || operation.equals("/ep004-shot06-selected-voice")
                         || operation.equals("/ep004-shot06-previous-video")
                         || operation.equals("/ep004-shot07-selected-voice")
                         || operation.equals("/ep004-shot07-previous-video")
                         || operation.equals("/ep004-shot08-selected-voice")
                         || operation.equals("/ep004-shot08-previous-video")
                         || operation.equals("/ep004-shot09-selected-voice")
                         || operation.equals("/ep004-shot09-previous-video")
                         || operation.equals("/ep004-shot10-selected-voice")
                         || operation.equals("/ep004-shot10-previous-video")
                          || operation.equals("/ep004-shot11-selected-voice")
                          || operation.equals("/ep004-shot11-previous-video")
                          || operation.equals("/ep004-shot12-selected-voice")
                          || operation.equals("/ep004-shot12-previous-video")
                          || operation.equals("/ep004-shot13-selected-voice")
                          || operation.equals("/ep004-shot13-previous-video")
                          || operation.equals("/ep004-shot14-selected-voice")
                          || operation.equals("/ep004-shot14-previous-video")
                          || operation.equals("/ep004-shot15-selected-voice")
                          || operation.equals("/ep004-shot15-previous-video")
                        || factorySourceOperation(operation)
                        || ep002MasterSourceOperation(operation)));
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

    private static WorkloadRoute controlCodeRoute(String method,String path){
        if(method!=null&&!"POST".equals(method))return null;
        if(path.equals("/api/v1/worker/control-code/claim"))return new WorkloadRoute("CONTROL_CODE",null);
        if(path.matches("^/api/v1/worker/control-code/[0-9a-fA-F-]{36}/complete$")){
            String id=path.substring("/api/v1/worker/control-code/".length(),path.length()-"/complete".length());
            try{if(UUID.fromString(id).toString().equalsIgnoreCase(id))return new WorkloadRoute("CONTROL_CODE",null);}catch(IllegalArgumentException ignored){}
        }
        return null;
    }

    private static WorkloadRoute verificationRoute(String method,String path) {
        String prefix="/api/v1/worker/verification/";
        if (!path.startsWith(prefix))return null;
        String remaining=path.substring(prefix.length());
        if ("claim".equals(remaining))
            return method==null||"POST".equals(method)
                    ?new WorkloadRoute("VERIFICATION",null):null;
        int end=remaining.indexOf('/');
        if(end<1 || !remaining.substring(end).equals("/complete"))
            return null;
        String run=remaining.substring(0,end);
        try {
            if(!UUID.fromString(run).toString().equalsIgnoreCase(run))return null;
        }catch(IllegalArgumentException invalid) {return null;}
        return method==null||"POST".equals(method)
                ?new WorkloadRoute("VERIFICATION",null):null;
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
                "/factory-selected-voice", "/ep005-shot12-selected-voice", "/ep005-shot12-previous-video", "/ep005-shot11-selected-voice", "/ep005-shot11-previous-video", "/ep005-shot10-selected-voice", "/ep005-shot10-previous-video", "/ep005-shot09-selected-voice", "/ep005-shot09-previous-video", "/ep005-shot08-selected-voice", "/ep005-shot08-previous-video", "/ep005-shot07-selected-voice", "/ep005-shot07-previous-video", "/ep005-shot06-selected-voice", "/ep005-shot06-previous-video", "/ep005-shot05-selected-voice", "/ep005-shot05-previous-video", "/ep005-shot04-selected-voice", "/ep005-shot04-previous-video", "/ep005-shot03-selected-voice", "/ep005-shot03-previous-video", "/ep005-shot02-selected-voice", "/ep005-shot02-previous-video", "/ep006-shot01-selected-voice", "/ep007-shot01-selected-voice", "/ep0072-shot01-selected-voice", "/ep0072-shot02-selected-voice", "/ep0072-shot02-previous-video", "/ep0072-shot03-selected-voice", "/ep0072-shot03-previous-video", "/ep0072-shot04-selected-voice", "/ep0072-shot04-previous-video", "/ep007-shot02-selected-voice", "/ep007-shot02-previous-video", "/ep007-shot03-selected-voice", "/ep007-shot03-previous-video", "/ep007-shot04-selected-voice", "/ep007-shot04-previous-video", "/ep007-shot05-selected-voice", "/ep007-shot05-previous-video", "/ep007-shot06-selected-voice", "/ep007-shot06-previous-video", "/ep005-shot01-selected-voice", "/ep004-shot01-selected-voice",
                "/ep004-shot02-selected-voice", "/ep004-shot03-selected-voice",
                 "/ep004-shot03-previous-video",
                 "/ep004-shot04-selected-voice", "/ep004-shot04-previous-video",
                 "/ep004-shot05-selected-voice", "/ep004-shot05-previous-video",
                 "/ep004-shot06-selected-voice", "/ep004-shot06-previous-video",
                 "/ep004-shot07-selected-voice", "/ep004-shot07-previous-video",
                 "/ep004-shot08-selected-voice", "/ep004-shot08-previous-video",
                 "/ep004-shot09-selected-voice", "/ep004-shot09-previous-video",
                 "/ep004-shot10-selected-voice", "/ep004-shot10-previous-video",
                  "/ep004-shot11-selected-voice", "/ep004-shot11-previous-video",
                  "/ep004-shot12-selected-voice", "/ep004-shot12-previous-video",
                  "/ep004-shot13-selected-voice", "/ep004-shot13-previous-video",
                  "/ep004-shot14-selected-voice", "/ep004-shot14-previous-video",
                  "/ep004-shot15-selected-voice", "/ep004-shot15-previous-video").contains(operation) && !factorySourceOperation(operation)
                && !ep002MasterSourceOperation(operation))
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

    private static boolean ep002MasterSourceOperation(String operation) {
        if (!operation.startsWith("/ep002-master-source/")) return false;
        String sourceId = operation.substring("/ep002-master-source/".length());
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
