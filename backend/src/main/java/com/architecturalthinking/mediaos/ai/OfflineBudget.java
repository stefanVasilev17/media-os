package com.architecturalthinking.mediaos.ai;

import java.util.*;
import static com.architecturalthinking.mediaos.ai.UniversalAiGateway.*;

public final class OfflineBudget implements Budget {
    public record Entry(Scope scope, String provider, long held, State state) {}
    private final Map<UUID,Entry> entries = new HashMap<>();
    private final long globalLimit, providerLimit, taskLimit;
    public OfflineBudget(long globalLimit,long providerLimit,long taskLimit) {
        if (globalLimit < 0 || providerLimit < 0 || taskLimit < 0) throw new IllegalArgumentException("Invalid limits");
        this.globalLimit=globalLimit; this.providerLimit=providerLimit; this.taskLimit=taskLimit;
    }
    @Override public synchronized boolean reserve(UUID id, Scope scope,String provider,long charge) {
        if (charge <= 0 || entries.containsKey(id)) return false;
        long global=0, perProvider=0, perTask=0;
        for (Entry e:entries.values()) {
            global=Math.addExact(global,e.held());
            if (e.provider().equals(provider)) perProvider=Math.addExact(perProvider,e.held());
            if (e.scope().episodeId().equals(scope.episodeId()) && e.scope().taskId().equals(scope.taskId()))
                perTask=Math.addExact(perTask,e.held());
        }
        if (charge > globalLimit-global || charge > providerLimit-perProvider || charge > taskLimit-perTask) return false;
        entries.put(id,new Entry(scope,provider,charge,State.RESERVED)); return true;
    }
    @Override public synchronized void settle(UUID id,long charge) {
        Entry e=reserved(id);
        if(charge<0 || charge>e.held()) throw new IllegalArgumentException("Charge exceeds reservation");
        entries.put(id,new Entry(e.scope(),e.provider(),charge,State.SETTLED));
    }
    @Override public synchronized void uncertain(UUID id) {
        Entry e=reserved(id); entries.put(id,new Entry(e.scope(),e.provider(),e.held(),State.UNCERTAIN));
    }
    @Override public synchronized void release(UUID id) {
        Entry e=reserved(id); entries.put(id,new Entry(e.scope(),e.provider(),0,State.RELEASED));
    }
    public synchronized Entry entry(UUID id) { return entries.get(id); }
    private Entry reserved(UUID id) {
        Entry e=entries.get(id);
        if(e==null || e.state()!=State.RESERVED) throw new IllegalStateException("Reservation not active");
        return e;
    }
}
