package com.architecturalthinking.mediaos.system;

import com.architecturalthinking.mediaos.ai.UniversalAiGateway;
import java.util.UUID;

/** A synchronous, one-attempt lease created ONLY by the existing spend guard after preview consumption. */
public final class AiGatewayLease {
    private static final ThreadLocal<Lease> CURRENT=new ThreadLocal<>();
    private AiGatewayLease(){}
    record Lease(UUID callId, UniversalAiGateway.Scope scope, String model, int maxTokens, boolean used) {}
    static AutoCloseable open(UUID callId,String previewId,String episode,String operation,String model,int maxTokens) {
        if(CURRENT.get()!=null) throw new IllegalStateException("Nested AI lease denied");
        var actor=DirectorIdentity.requireDirector();
        var scope=new UniversalAiGateway.Scope(actor.auditName(),episode,operation,UUID.fromString(previewId.trim()).toString());
        CURRENT.set(new Lease(callId,scope,model,maxTokens,false));
        return CURRENT::remove;
    }
    public static boolean routeAllowed(String route,String operation) {
        return switch(route) {
            case "director" -> operation.startsWith("DIRECTOR_");
            case "topic" -> "TOPIC_CANDIDATES".equals(operation);
            case "research" -> "EPISODE_SCOPED_RESEARCH".equals(operation);
            case "shot-revision" -> "SHOT_REVISION_REVISE".equals(operation);
            case "creative" -> java.util.Set.of("SCRIPT_GENERATE","SCRIPT_REVISE","SCENE_GENERATE","SCENE_REVISE").contains(operation);
            default -> false;
        };
    }
    public static UniversalAiGateway.Request claim(String model,String routeId,java.util.List<UniversalAiGateway.Message> messages,int outputTokens,
                                                    java.util.Set<UniversalAiGateway.Capability> caps) {
        var lease=CURRENT.get();
        if(lease==null || lease.used() || !lease.model().equals(model) || !routeAllowed(routeId,lease.scope().taskId()) || outputTokens<1 || outputTokens>lease.maxTokens() ||
           !lease.scope().principalId().equals(DirectorIdentity.requireDirector().auditName()))
            throw new UniversalAiGateway.Rejected("APPROVED_LEASE_REQUIRED");
        CURRENT.set(new Lease(lease.callId(),lease.scope(),lease.model(),lease.maxTokens(),true));
        return new UniversalAiGateway.Request(lease.callId(),lease.scope(),routeId,messages,caps,java.util.List.of(),outputTokens);
    }
    public static boolean matches(UniversalAiGateway.Request req,UniversalAiGateway.Route route) {
        var lease=CURRENT.get();
        return lease!=null && lease.used() && lease.callId().equals(req.id()) && lease.scope().equals(req.scope()) && routeAllowed(req.routeId(),lease.scope().taskId()) &&
            lease.model().equals(route.model()) && req.maxOutputTokens()<=lease.maxTokens() &&
            lease.scope().principalId().equals(DirectorIdentity.requireDirector().auditName());
    }
}
