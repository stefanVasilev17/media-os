package com.architecturalthinking.mediaos.workflow;

import java.util.*;

/** Read-only selection, never an authorization or queue admission token. */
public final class SceneProductionPreflight {
    private SceneProductionPreflight() {}
    public record Selection(String status, String shotKey, int lockedPrefix,
                            List<String> blockers, boolean canQueueRender) {}
    static Selection blocked(String status, String shotKey, int prefix, String reason) {
        return new Selection(status, shotKey, prefix, List.of(reason), false);
    }
    public static boolean eligible(String episode) {
        return SceneSpecIntake.eligibleEpisode(episode) && !"EP900".equals(episode);
    }
    /** Lock identities here are database metadata, not proof of actual playable media. */
    public static Selection select(String episode, int count, List<String> locks,
                                   boolean filmExists, boolean activeWork, boolean priorRenderExists) {
        if (!eligible(episode)) return blocked("BLOCKED",null,0,"PROTECTED_OR_SYNTHETIC_EPISODE");
        if (count < 1 || count > 40 || locks == null)
            return blocked("BLOCKED",null,0,"INVALID_SHOT_INVENTORY");
        Set<String> valid=new HashSet<>();
        for (int i=1;i<=count;i++) valid.add(key(i));
        Set<String> observed=new HashSet<>();
        for (String lock:locks) {
            if (lock==null || !valid.contains(lock) || !observed.add(lock))
                return blocked("BLOCKED",null,0,"INVALID_LOCK_INVENTORY");
        }
        int prefix=0;
        while(prefix<count && observed.contains(key(prefix+1))) prefix++;
        if (prefix!=observed.size()) return blocked("BLOCKED",null,prefix,"NONCONTIGUOUS_LOCKS");
        if (filmExists) return blocked("BLOCKED",null,prefix,"EXISTING_FILM_PROTECTED");
        if (prefix==count) return blocked("REVIEW_REQUIRED",null,prefix,"ALL_LOCK_ROWS_PRESENT_MEDIA_NOT_VERIFIED");
        String next=key(prefix+1);
        if (activeWork) return blocked("WAIT",next,prefix,"ACTIVE_SHARED_RENDER_WORK");
        // No implicit retry, supersession, approval, or inference from a successful render row.
        if (priorRenderExists) return blocked("REVIEW_REQUIRED",next,prefix,"EXISTING_RENDER_HISTORY_REQUIRES_REVIEW");
        if (prefix>0) return blocked("BLOCKED",next,prefix,"PREDECESSOR_MEDIA_AND_CONTINUITY_NOT_VERIFIED");
        return new Selection("PLAN_REVIEW_ONLY",next,0,List.of(
                "NATIVE_BUILD_AND_FRAME_EVIDENCE_REQUIRED",
                "PROTOTYPE_APPROVAL_AND_ASSET_COMPATIBILITY_REQUIRED",
                "EXACT_WORKER_PLAN_CAPABILITY_REQUIRED",
                "VOICE_AND_STORAGE_BYTE_VERIFICATION_REQUIRED",
                "ATOMIC_QUEUE_ADMISSION_AND_DIRECTOR_CPU_APPROVAL_REQUIRED"),false);
    }
    private static String key(int i) {return String.format(Locale.ROOT,"SHOT%02d",i);}
}
