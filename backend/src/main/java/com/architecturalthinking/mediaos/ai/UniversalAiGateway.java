package com.architecturalthinking.mediaos.ai;

import java.util.*;

public final class UniversalAiGateway {
    public enum Capability { TEXT, JSON_OBJECT, STRICT_SCHEMA, TOOLS, STREAM, THINKING }
    public enum Protocol { CHAT_COMPLETIONS, RESPONSES }
    public enum State { RESERVED, SETTLED, UNCERTAIN, RELEASED }
    public record Route(String provider, String model, Protocol protocol, String secretRef,
                        Set<Capability> capabilities, boolean enabled, long maxChargeMicros) {
        public Route {
            Objects.requireNonNull(provider); Objects.requireNonNull(model); Objects.requireNonNull(protocol);
            if (!secretRef.matches("[A-Z][A-Z0-9_]{2,100}") || maxChargeMicros <= 0)
                throw new IllegalArgumentException("Invalid route");
            capabilities = Set.copyOf(capabilities);
        }
    }
    public record Scope(String principalId, String episodeId, String taskId, String approvalId) {
        public Scope {
            for (String value : List.of(principalId, episodeId, taskId, approvalId))
                if (value.isBlank()) throw new IllegalArgumentException("Missing scope");
        }
    }
    public record Message(String role, String content) {
        public Message {
            if (!Set.of("system", "user", "assistant").contains(role)) throw new IllegalArgumentException("Unsupported role");
            Objects.requireNonNull(content);
        }
    }
    public record ToolCall(String id, String name, String arguments) {}
    public record Usage(long inputTokens, long outputTokens, long cachedInputTokens, long reasoningTokens) {
        public Usage(long inputTokens,long outputTokens) { this(inputTokens,outputTokens,0,0); }
        public Usage { if (inputTokens < 0 || outputTokens < 0 || cachedInputTokens < 0 || reasoningTokens < 0 || cachedInputTokens > inputTokens || reasoningTokens > outputTokens) throw new IllegalArgumentException("Invalid usage"); }
    }
    public record Request(UUID id, Scope scope, String routeId, List<Message> messages,
                          Set<Capability> required, int maxOutputTokens) {
        public Request {
            Objects.requireNonNull(id); Objects.requireNonNull(scope); Objects.requireNonNull(routeId);
            messages=List.copyOf(messages); required=Set.copyOf(required);
            if(messages.isEmpty() || maxOutputTokens<1 || maxOutputTokens>EngineeringDailyPolicy.MAX_OUTPUT)
                throw new IllegalArgumentException("Invalid engineering request");
        }
    }
    public record Result(String providerId, String text, List<ToolCall> tools, Usage usage, String finishReason,String reasoning) {
        public Result(String providerId,String text,List<ToolCall> tools,Usage usage,String finishReason) {
            this(providerId,text,tools,usage,finishReason,"");
        }
        public Result { tools = List.copyOf(tools); Objects.requireNonNull(finishReason); }
    }
    public interface Registry { Route resolve(String routeId); }
    public interface Authorization { boolean permits(Request request, Route route); }
    public interface Secrets { Optional<String> resolve(String reference); }
    public interface Adapter { Result execute(Route route, Request request, String secret) throws Exception; }
    public interface Budget {
        boolean reserve(UUID id, Scope scope, String provider, long maximumMicros);
        void settle(UUID id, long chargeMicros);
        void uncertain(UUID id);
        void release(UUID id);
    }
    public interface Pricing { long actualChargeMicros(Route route, Usage usage); }
    public interface ChargeBound { long maximumMicros(Route route, Request request); }
    public static final class Rejected extends RuntimeException {
        public Rejected(String code) { super(code); }
    }
    private final Registry registry;
    private final Authorization authorization;
    private final Secrets secrets;
    private final Budget budget;
    private final Pricing pricing;
    private final ChargeBound bound;
    private final Map<Protocol,Adapter> adapters;
    public UniversalAiGateway(Registry registry, Authorization authorization, Secrets secrets,
                              Budget budget, Pricing pricing, Map<Protocol,Adapter> adapters) {
        this(registry,authorization,secrets,budget,pricing,adapters,(route,request)->route.maxChargeMicros());
    }
    public UniversalAiGateway(Registry registry, Authorization authorization, Secrets secrets, Budget budget, Pricing pricing, Map<Protocol,Adapter> adapters, ChargeBound bound) {
        this.registry=Objects.requireNonNull(registry); this.authorization=Objects.requireNonNull(authorization);
        this.secrets=Objects.requireNonNull(secrets); this.budget=Objects.requireNonNull(budget);
        this.pricing=Objects.requireNonNull(pricing); this.adapters=Map.copyOf(adapters); this.bound=Objects.requireNonNull(bound);
    }
    public Result execute(Request request) {
        Route route = registry.resolve(request.routeId());
        if (route == null || !route.enabled() || !authorization.permits(request,route)) throw new Rejected("ROUTE_DENIED");
        if (!route.capabilities().containsAll(request.required())) throw new Rejected("CAPABILITY_DENIED");
        Adapter adapter = adapters.get(route.protocol());
        if (adapter == null) throw new Rejected("ADAPTER_UNAVAILABLE");
        String secret = secrets.resolve(route.secretRef()).filter(s -> !s.isBlank()).orElseThrow(() -> new Rejected("SECRET_UNAVAILABLE"));
        long maximum=bound.maximumMicros(route,request);
        if(maximum<=0 || maximum>route.maxChargeMicros()) throw new Rejected("PRE_DISPATCH_CHARGE_BOUND");
        if (!budget.reserve(request.id(),request.scope(),route.provider(),maximum)) throw new Rejected("BUDGET_OR_DUPLICATE");
        Result result;
        try {
            // Exactly one attempt: never retry a potentially accepted upstream operation.
            result = Objects.requireNonNull(adapter.execute(route,request,secret));
            if (result.usage() == null) throw new Rejected("USAGE_MISSING");
            if("deepseek".equals(route.provider()) && (result.usage().inputTokens()>1_000_000L || result.usage().outputTokens()>request.maxOutputTokens())) throw new Rejected("PROVIDER_TOKEN_LIMIT_EXCEEDED");
            long charge = pricing.actualChargeMicros(route,result.usage());
            if (charge < 0 || charge > maximum) throw new Rejected("CHARGE_BOUND_EXCEEDED");
            budget.settle(request.id(),charge);
        } catch (Exception failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            org.slf4j.LoggerFactory.getLogger(UniversalAiGateway.class).warn("AI call {} uncertain, exception_type={}",request.id(),failure.getClass().getSimpleName());
            budget.uncertain(request.id());
            throw new Rejected("UPSTREAM_OR_SETTLEMENT_UNCERTAIN");
        }
        if (!result.tools().isEmpty())
            throw new Rejected("UNDECLARED_TOOL");
        return result;
    }
}
