package com.architecturalthinking.mediaos.ai;

import java.util.Objects;
import java.util.function.Consumer;

/** Synchronous request-local progress, never exposes raw unvalidated text or reasoning. */
public final class GatewayProgress {
    private static final ThreadLocal<Consumer<String>> SINK=new ThreadLocal<>();
    private GatewayProgress(){}
    public static AutoCloseable open(Consumer<String> sink) {
        if(SINK.get()!=null) throw new IllegalStateException("Nested progress scope");
        SINK.set(Objects.requireNonNull(sink));
        return SINK::remove;
    }
    public static boolean active(){return SINK.get()!=null;}
    static void accept(UniversalAiGateway.Event event) {
        var sink=SINK.get();
        if(sink!=null && event instanceof UniversalAiGateway.TextDelta) sink.accept("RECEIVING");
        if(sink!=null && event instanceof UniversalAiGateway.UsageEvent) sink.accept("VALIDATING");
    }
}
