package com.architecturalthinking.mediaos.workflow;

import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanDirectorReviewPolicy.*;

/** Conservative boundary-layout check for the current unmodified frame adapter. It is NOT
 * decoded-pixel evidence. The current adapter has no carried flow state: such seams block.
 * Do not turn the returned digest into CPU or assembly authorization. */
final class ScenePlanBoundaryContinuity {
    record Boundary(String status,String layoutSha256,List<String> blockers,boolean canAdmit){}
    static Boundary inspect(Plan previous,Plan next){
        ScenePlanExecutionContract.verifyPlan(previous);ScenePlanExecutionContract.verifyPlan(next);
        if(!previous.flows().isEmpty())return blocked("PREDECESSOR_FLOW_CARRY_NOT_SUPPORTED");
        // Every node is visible on the final frame by the validated half-open window.
        List<NodePlan> visible=next.nodes().stream().filter(n->n.revealStart()==0).toList();
        if(visible.size()!=previous.nodes().size()||visible.stream().anyMatch(n->n.revealEnd()!=1))
            return blocked("BOUNDARY_VISIBILITY_OR_REVEAL_MISMATCH");
        List<String> f=new ArrayList<>(List.of("mediaos.scene-plan.boundary-layout.v1",previous.fingerprint(),next.fingerprint()));
        for(int i=0;i<visible.size();i++){
            var a=previous.nodes().get(i);var b=visible.get(i);
            if(!layout(a).equals(layout(b)))return blocked("BOUNDARY_NODE_LAYOUT_MISMATCH");
            f.addAll(layout(a));
        }
        if(next.flows().stream().anyMatch(x->x.startFrame()==0))return blocked("BOUNDARY_FLOW_MISMATCH");
        return new Boundary("LAYOUT_MATCH_ONLY",digest(f),List.of("DECODED_PIXEL_SEAM_AND_DIRECTOR_CONTINUITY_REVIEW_REQUIRED"),false);
    }
    /** V2 state validation for an already receipt-bound seam. Never claims pixel equality. */
    static Boundary inspect(ContinuedPlan wire){
        try{ScenePlanExecutionContract.verifyContinuedPlan(wire);}
        catch(IllegalArgumentException ex){return blocked("CONTINUED_BOUNDARY_STATE_MISMATCH");}
        return new Boundary("V2_STATE_MATCH_ONLY",digest(List.of("mediaos.scene-plan.boundary-state.v2",
                wire.predecessorStateSha256(),wire.plan().fingerprint())),
                List.of("DECODED_PIXEL_SEAM_AND_DIRECTOR_CONTINUITY_REVIEW_REQUIRED"),false);
    }
    private static List<String> layout(NodePlan n){return List.of(n.id(),n.component(),n.blob(),n.label(),Integer.toString(n.centerX()),Integer.toString(n.top()),Integer.toString(n.width()),Integer.toString(n.height()));}
    private static Boundary blocked(String reason){return new Boundary("BLOCKED",null,List.of(reason),false);}
}
