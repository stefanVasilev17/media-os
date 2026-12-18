package com.architecturalthinking.mediaos.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.*;

public final class LegacyResponsesCompatibility {
    private static final URI ENDPOINT=URI.create("https://api.openai.com/v1/responses");
    private LegacyResponsesCompatibility() {}
    public static HttpResponse<String> send(HttpClient existingClient,HttpRequest existingRequest)
        throws IOException,InterruptedException {
        validate(existingRequest);
        if(existingClient.followRedirects()!=HttpClient.Redirect.NEVER) throw new IllegalArgumentException("Redirects denied");
        // Preserve the exact existing request, structured schema, timeout and response/usage shape.
        return existingClient.send(existingRequest,HttpResponse.BodyHandlers.ofString());
    }
    static void validate(HttpRequest request) {
        if(!ENDPOINT.equals(request.uri()) || !"POST".equals(request.method()))
            throw new IllegalArgumentException("Legacy Responses endpoint denied");
    }
    public static Map<String,Object> normalizedUsageEnvelope(UniversalAiGateway.Usage usage) {
        return Map.of("usage",Map.of("input_tokens",usage.inputTokens(),"output_tokens",usage.outputTokens(),
            "total_tokens",Math.addExact(usage.inputTokens(),usage.outputTokens()),
            "input_tokens_details",Map.of("cached_tokens",usage.cachedInputTokens()),
            "output_tokens_details",Map.of("reasoning_tokens",usage.reasoningTokens())));
    }
}
