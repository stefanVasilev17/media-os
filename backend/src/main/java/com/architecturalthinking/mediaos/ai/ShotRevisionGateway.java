package com.architecturalthinking.mediaos.ai;

import com.architecturalthinking.mediaos.system.AiRuntimePolicyService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

/** Scoped adapter for the existing SHOT revision workflow. No tools or automatic retries. */
@Component
@ConditionalOnProperty(name="mediaos.ai.shot-revision-gateway.enabled", havingValue="true")
public class ShotRevisionGateway {
    public static final String TASK = "SHOT_REVISION_REVISE";
    public static final int MAX_OUTPUT = 5500;
    private static final long MAX_INPUT = 96_000;
    private static final String KEY = "DEEPSEEK_API_KEY", ROUTE = "shot-revision";
    private static final Set<Capability> CAPS = Set.of(Capability.TEXT, Capability.JSON_OBJECT);
    private final ObjectMapper mapper;
    private final UniversalAiGateway gateway;
    private final String model, secret;
    private final long maximum, inputRate, outputRate;

    public ShotRevisionGateway(ObjectMapper mapper, DataSource source, AiRuntimePolicyService policy,
            ProviderAdapters.Transport transport,
            @Value("${mediaos.ai.director-gateway.model:deepseek-flash}") String model,
            @Value("${mediaos.ai.director-gateway.input-micros-per-million:0}") long inputRate,
            @Value("${mediaos.ai.director-gateway.output-micros-per-million:0}") long outputRate,
            @Value("${mediaos.ai.director-gateway.max-charge-micros:0}") long cap,
            @Value("${DEEPSEEK_API_KEY:}") String secret) {
        if (!Set.of("deepseek-flash", "deepseek-v4-pro").contains(model)
                || inputRate < EngineeringDailyPolicy.inputRate(model)
                || outputRate < EngineeringDailyPolicy.outputRate(model) || cap <= 0)
            throw new IllegalArgumentException("Invalid SHOT gateway pricing or model configuration");
        this.mapper = mapper.copy().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.model = model;
        this.secret = secret;
        this.inputRate = inputRate;
        this.outputRate = outputRate;
        var route = new Route("deepseek", model, Protocol.CHAT_COMPLETIONS, KEY, CAPS, true, cap);
        var pricing = new TokenPricing(Map.of("deepseek/"+model, new TokenPricing.Rates(inputRate,inputRate,outputRate)));
        maximum = pricing.actualChargeMicros(route, new Usage(MAX_INPUT, MAX_OUTPUT));
        if (maximum > cap) throw new IllegalArgumentException("SHOT gateway cap does not cover the bound");
        var adapter = ProviderAdapters.deepSeek(transport);
        gateway = new UniversalAiGateway(id -> ROUTE.equals(id) ? route : null,
                (q,r) -> policy.shotRevisionPaidAiEnabled() && TASK.equals(q.scope().taskId())
                        && principal().equals(q.scope().principalId()),
                key -> KEY.equals(key) && configured() ? Optional.of(secret) : Optional.empty(),
                JdbcAiBudget.forShot(source,maximum), pricing, Map.of(Protocol.CHAT_COMPLETIONS, (r,q,key) -> {
                    var result = adapter.execute(r,q,key);
                    if (result.usage() != null && result.usage().inputTokens() > MAX_INPUT)
                        throw new Rejected("SHOT_INPUT_TOKEN_BOUND_EXCEEDED");
                    return result;
                }), (r,q) -> maximum);
    }

    public String model() { return model; }
    public boolean configured() { return secret != null && !secret.isBlank(); }
    public long maximum() { return maximum; }
    public String binding() { return "|DEEPSEEK="+model+":"+inputRate+":"+outputRate+":"+maximum+":"+MAX_OUTPUT; }

    public JsonNode generate(UUID call, UUID episode, UUID authorization, String system, String user) throws Exception {
        // Byte bound reserves input tokens conservatively, including message overhead.
        if (system.getBytes(StandardCharsets.UTF_8).length + user.getBytes(StandardCharsets.UTF_8).length > MAX_INPUT-1024)
            throw new Rejected("SHOT_CONTEXT_TOO_LARGE");
        var result = gateway.execute(new Request(call,
                new Scope(principal(),episode.toString(),TASK,authorization.toString()),
                ROUTE,List.of(new Message("system",system),new Message("user",user)),CAPS,List.of(),MAX_OUTPUT));
        var u = result.usage();
        com.architecturalthinking.mediaos.system.AiUsageCapture.capture(mapper.valueToTree(Map.of("usage", Map.of(
                "input_tokens",u.inputTokens(),"output_tokens",u.outputTokens(),"total_tokens",u.inputTokens()+u.outputTokens(),
                "input_tokens_details",Map.of("cached_tokens",u.cachedInputTokens()),
                "output_tokens_details",Map.of("reasoning_tokens",u.reasoningTokens())))));
        if (!"stop".equals(result.finishReason()) || result.text().length() > 80_000)
            throw new Rejected("INCOMPLETE_SHOT_PROPOSAL");
        return mapper.readTree(result.text());
    }

    private static String principal() {
        var actor = DirectorIdentity.requireDirector();
        return actor.issuer()+"|"+actor.subject();
    }
}
