package com.architecturalthinking.mediaos.ai;

import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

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
    public record Tool(String name, String description, Map<String,Object> schema) {
        public Tool { schema = Map.copyOf(schema); }
    }
    public record ToolCall(String id, String name, String arguments) {}
    public record Usage(long inputTokens, long outputTokens, long cachedInputTokens, long reasoningTokens) {
        public Usage(long inputTokens,long outputTokens) { this(inputTokens,outputTokens,0,0); }
        public Usage { if (inputTokens < 0 || outputTokens < 0 || cachedInputTokens < 0 || reasoningTokens < 0 || cachedInputTokens > inputTokens || reasoningTokens > outputTokens) throw new IllegalArgumentException("Invalid usage"); }
    }
    /** A validated replay is typed, not caller-provided arbitrary provider messages. */
    public record Replay(Result assistant,List<Tool> definitions,List<ToolReplay.ToolResult> results) {
        public Replay { Objects.requireNonNull(assistant); definitions=List.copyOf(definitions); results=List.copyOf(results); }
    }
    public record Request(UUID id, Scope scope, String routeId, List<Message> messages,
                          Set<Capability> required, List<Tool> tools, int maxOutputTokens, Replay replay) {
        public Request(UUID id,Scope scope,String routeId,List<Message> messages,Set<Capability> required,List<Tool> tools,int maxOutputTokens) {
            this(id,scope,routeId,messages,required,tools,maxOutputTokens,null);
        }
        public Request {
            Objects.requireNonNull(id); Objects.requireNonNull(scope); Objects.requireNonNull(routeId);
            messages = List.copyOf(messages); required = Set.copyOf(required); tools = List.copyOf(tools);
            if (messages.isEmpty() || maxOutputTokens < 1 || maxOutputTokens > 384000)
                throw new IllegalArgumentException("Invalid request");
            if ((!tools.isEmpty() || replay!=null) && !required.contains(Capability.TOOLS)) throw new IllegalArgumentException("Missing tool capability");
            if (replay!=null && (!tools.isEmpty() || !required.contains(Capability.THINKING))) throw new IllegalArgumentException("Invalid bounded continuation");
            if (tools.stream().map(Tool::name).distinct().count() != tools.size()) throw new IllegalArgumentException("Duplicate tool");
        }
    }
    public record Result(String providerId, String text, List<ToolCall> tools, Usage usage, String finishReason,String reasoning) {
        public Result(String providerId,String text,List<ToolCall> tools,Usage usage,String finishReason) {
            this(providerId,text,tools,usage,finishReason,"");
        }
        public Result { tools = List.copyOf(tools); Objects.requireNonNull(finishReason); }
    }
    public sealed interface Event permits TextDelta, ToolDelta, UsageEvent, Completed, ReasoningDelta {}
    public record TextDelta(String text) implements Event {}
    public record ReasoningDelta(String text) implements Event {}
    public record ToolDelta(int index, String id, String name, String arguments) implements Event {}
    public record UsageEvent(Usage usage) implements Event {}
    public record Completed(String finishReason) implements Event {}
    public interface Registry { Route resolve(String routeId); }
    public interface Authorization { boolean permits(Request request, Route route); }
    public interface Secrets { Optional<String> resolve(String reference); }
    public interface Adapter { Result execute(Route route, Request request, String secret) throws Exception; default boolean supportsStreaming(){return false;} default Result execute(Route route, Request request, String secret, java.util.function.Consumer<Event> sink) throws Exception {return execute(route,request,secret);} }
    public interface Budget {
        boolean reserve(UUID id, Scope scope, String provider, long maximumMicros);
        void settle(UUID id, long chargeMicros);
        void uncertain(UUID id);
        void release(UUID id);
    }
    public interface Pricing { long actualChargeMicros(Route route, Usage usage); }
    public interface ChargeBound { long maximumMicros(Route route, Request request); }
    public static final class RegistryMap implements Registry {
        private final AtomicReference<Map<String,Route>> routes;
        public RegistryMap() { this(Map.of()); }
        public RegistryMap(Map<String,Route> initial) { routes=new AtomicReference<>(Map.copyOf(initial)); }
        public Route resolve(String id) { return routes.get().get(id); }
        public void replaceTrustedSnapshot(Map<String,Route> snapshot) { routes.set(Map.copyOf(snapshot)); }
    }
    public static final class Rejected extends RuntimeException {
        public Rejected(String code) { super(code); }
    }
    /** Pricing snapshot for local planning only; performs no authorization, reservation or dispatch. */
    public ParentAllocationEstimator.Estimate estimateParentAllocation(ParentAllocationEstimator.Identity identity,
                                                                       int planningReviewCalls) {
        // Future planning/review prompt sizes are not known at start. Use the existing
        // worst-case engineering route and token limits, never an instruction-size proxy.
        String routeId = EngineeringDailyPolicy.PRO_ROUTE;
        var route = registry.resolve(routeId);
        if (route == null || !route.enabled() || !"deepseek".equals(route.provider())
                || !EngineeringDailyPolicy.PRO.equals(route.model())
                || !(pricing instanceof TokenPricing tokenPricing)) {
            throw new IllegalStateException("Verified parent gateway pricing unavailable");
        }
        var rates = tokenPricing.ratesFor(route);
        if (rates == null) throw new IllegalStateException("Verified parent gateway pricing unavailable");
        return ParentAllocationEstimator.estimate(new ParentAllocationEstimator.Input(identity,
                routeId, route.model(), new ParentAllocationEstimator.VerifiedPricing(routeId,
                route.model(), rates.uncachedInputMicrosPerMillion(), rates.cachedInputMicrosPerMillion(),
                rates.outputMicrosPerMillion()), 1_000_000L, EngineeringDailyPolicy.MAX_OUTPUT,
                planningReviewCalls, route.maxChargeMicros()));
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
    public Result execute(Request request) {return execute(request,event->{});}
    public Result execute(Request request,java.util.function.Consumer<Event> sink) {
        Objects.requireNonNull(sink);
        Route route = registry.resolve(request.routeId());
        if (route == null || !route.enabled() || !authorization.permits(request,route)) throw new Rejected("ROUTE_DENIED");
        if (!route.capabilities().containsAll(request.required())) throw new Rejected("CAPABILITY_DENIED");
        if (request.replay()!=null && route.protocol()!=Protocol.CHAT_COMPLETIONS) throw new Rejected("REPLAY_PROTOCOL_DENIED");
        if ((request.required().contains(Capability.STREAM) && route.protocol()!=Protocol.CHAT_COMPLETIONS) || request.required().contains(Capability.STRICT_SCHEMA))
            throw new Rejected("CAPABILITY_NOT_IMPLEMENTED");
        Adapter adapter = adapters.get(route.protocol());
        if (adapter == null) throw new Rejected("ADAPTER_UNAVAILABLE");
        if(request.required().contains(Capability.STREAM) && !adapter.supportsStreaming()) throw new Rejected("CAPABILITY_NOT_IMPLEMENTED");
        String secret = secrets.resolve(route.secretRef()).filter(s -> !s.isBlank()).orElseThrow(() -> new Rejected("SECRET_UNAVAILABLE"));
        long maximum=bound.maximumMicros(route,request);
        if(maximum<=0 || maximum>route.maxChargeMicros()) throw new Rejected("PRE_DISPATCH_CHARGE_BOUND");
        if (!budget.reserve(request.id(),request.scope(),route.provider(),maximum)) throw new Rejected("BUDGET_OR_DUPLICATE");
        Result result;
        try {
            // Exactly one attempt: never retry a potentially accepted upstream operation.
            result = Objects.requireNonNull(adapter.execute(route,request,secret,sink));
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
        Set<String> allowed = new HashSet<>();
        request.tools().forEach(t -> allowed.add(t.name()));
        if (result.tools().stream().anyMatch(t -> !allowed.contains(t.name())))
            throw new Rejected("UNDECLARED_TOOL");
        return result;
    }
}
