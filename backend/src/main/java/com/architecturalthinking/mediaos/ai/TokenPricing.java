package com.architecturalthinking.mediaos.ai;

import java.math.BigInteger;
import java.util.Map;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class TokenPricing implements Pricing {
    public record Rates(long uncachedInputMicrosPerMillion,long cachedInputMicrosPerMillion,long outputMicrosPerMillion) {
        public Rates {
            if(uncachedInputMicrosPerMillion<0 || cachedInputMicrosPerMillion<0 || outputMicrosPerMillion<0 ||
               cachedInputMicrosPerMillion>uncachedInputMicrosPerMillion) throw new IllegalArgumentException("Invalid rates");
        }
    }
    private final Map<String,Rates> rates;
    public TokenPricing(Map<String,Rates> rates) { this.rates=Map.copyOf(rates); }
    Rates ratesFor(Route route) {
        return rates.get(route.provider()+"/"+route.model());
    }

    @Override public long actualChargeMicros(Route route,Usage usage) {
        Rates r=rates.get(route.provider()+"/"+route.model());
        if(r==null) throw new IllegalArgumentException("Pricing missing");
        BigInteger amount=term(usage.inputTokens()-usage.cachedInputTokens(),r.uncachedInputMicrosPerMillion())
            .add(term(usage.cachedInputTokens(),r.cachedInputMicrosPerMillion()))
            .add(term(usage.outputTokens(),r.outputMicrosPerMillion()));
        return amount.add(BigInteger.valueOf(999999)).divide(BigInteger.valueOf(1000000)).longValueExact();
    }
    private static BigInteger term(long tokens,long rate) {
        return BigInteger.valueOf(tokens).multiply(BigInteger.valueOf(rate));
    }
}
