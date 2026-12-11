package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;

/** Read-only history gate, called with DB-owned rows under the admission transaction.
 * Does not authorize CPU or claim that a predecessor is visually continuous. */
final class ScenePlanAdmissionHistory {
    record Attempt(String shot, UUID render, UUID request, String status, String revisionSha,
                   String videoSha, boolean receiptVerified) {}
    private ScenePlanAdmissionHistory() {}
    static void requireNext(Scope scope, String target, UUID request, ScenePlanVisualRevision.Draft draft,
                            List<Attempt> history) {
        var progress=progress(scope);
        if(request==null||history==null||!Objects.equals(target,progress.nextShot())||target==null
                ||scope.existingFilm()||scope.activeWork()||scope.legacyApproval()) fail("ADMISSION_SCOPE_BLOCKED");
        Set<UUID> renders=new HashSet<>(), requests=new HashSet<>();
        List<Attempt> current=new ArrayList<>();
        int targetIndex=Integer.parseInt(target.substring(4));
        for(var a:history){
            if(a==null||a.shot()==null||!a.shot().matches("SHOT(0[1-9]|[1-3][0-9]|40)")
                    ||a.render()==null||a.request()==null||!renders.add(a.render())||!requests.add(a.request())
                    ||request.equals(a.request())||!"SUCCEEDED".equals(a.status())||!a.receiptVerified()
                    ||!sha(a.videoSha())||(a.revisionSha()!=null&&!sha(a.revisionSha()))) fail("UNVERIFIED_OR_DUPLICATE_RENDER_HISTORY");
            int index=Integer.parseInt(a.shot().substring(4));
            if(index>targetIndex)fail("FUTURE_RENDER_HISTORY");
            if(index==targetIndex)current.add(a);
        }
        for(var lock:scope.locks()){
            if(history.stream().noneMatch(a->a.render().equals(lock.renderId())&&a.shot().equals(lock.shotKey())&&a.videoSha().equals(lock.videoSha256())))
                fail("LOCKED_PREDECESSOR_RECEIPT_MISSING");
        }
        if(draft==null){if(!current.isEmpty())fail("EXISTING_RENDER_REQUIRES_REVISION");return;}
        if(!scope.packageId().equals(draft.packageId())||!target.equals(draft.shotKey())
                ||!scope.sourceSha256().equals(draft.sourceSha256())||!chainSha256(scope).equals(draft.predecessorChainSha256())
                ||current.size()!=draft.ordinal())fail("REVISION_HISTORY_CHANGED");
        Set<String> revisions=new HashSet<>();
        for(var a:current){if(!revisions.add(a.revisionSha())||Objects.equals(a.revisionSha(),draft.revisionSha256()))fail("REVISION_ALREADY_RENDERED");}
        if(!revisions.contains(null))fail("ORIGINAL_RENDER_MISSING");
        if(current.stream().noneMatch(a->a.render().equals(draft.parentRenderId())&&a.videoSha().equals(draft.parentVideoSha256())
                &&Objects.equals(a.revisionSha(),draft.parentRevisionSha256()))) fail("REVISION_PARENT_RENDER_MISMATCH");
    }
    private static void fail(String reason){throw new IllegalArgumentException(reason);}
}
