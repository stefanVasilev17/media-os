package com.architecturalthinking.mediaos.workflow;
import java.util.List;
public final class SceneProductionPreflightSmoke {
    private static int passed;
    static void expect(String ep,int count,List<String> locks,boolean film,boolean active,boolean prior,
                       String status,String shot,String reason) {
        var result=SceneProductionPreflight.select(ep,count,locks,film,active,prior);
        if(!status.equals(result.status())||!java.util.Objects.equals(shot,result.shotKey())
                ||!result.blockers().contains(reason)||result.canQueueRender())
            throw new AssertionError(result);
        System.out.println("PASS "+(++passed)+" "+ep+" "+status+" "+reason);
    }
    public static void main(String[] args) {
        for(String ep:List.of("EP001","EP002","EP003","EP004","EP005","EP006","EP007","EP900","EP0008","EP0080x"))
            expect(ep,2,List.of(),false,false,false,"BLOCKED",null,"PROTECTED_OR_SYNTHETIC_EPISODE");
        expect(null,2,List.of(),false,false,false,"BLOCKED",null,"PROTECTED_OR_SYNTHETIC_EPISODE");
        expect("EP008",0,List.of(),false,false,false,"BLOCKED",null,"INVALID_SHOT_INVENTORY");
        expect("EP008",41,List.of(),false,false,false,"BLOCKED",null,"INVALID_SHOT_INVENTORY");
        expect("EP008",2,null,false,false,false,"BLOCKED",null,"INVALID_SHOT_INVENTORY");
        expect("EP008",2,List.of("SHOT01","SHOT01"),false,false,false,"BLOCKED",null,"INVALID_LOCK_INVENTORY");
        expect("EP008",2,List.of("SHOT03"),false,false,false,"BLOCKED",null,"INVALID_LOCK_INVENTORY");
        expect("EP008",2,List.of("SHOT02"),false,false,false,"BLOCKED",null,"NONCONTIGUOUS_LOCKS");
        expect("EP008",2,List.of(),true,false,false,"BLOCKED",null,"EXISTING_FILM_PROTECTED");
        expect("EP008",2,List.of("SHOT02","SHOT01"),false,false,false,"REVIEW_REQUIRED",null,"ALL_LOCK_ROWS_PRESENT_MEDIA_NOT_VERIFIED");
        expect("EP008",2,List.of(),false,true,false,"WAIT","SHOT01","ACTIVE_SHARED_RENDER_WORK");
        expect("EP008",2,List.of(),false,false,true,"REVIEW_REQUIRED","SHOT01","EXISTING_RENDER_HISTORY_REQUIRES_REVIEW");
        expect("EP008",2,List.of("SHOT01"),false,false,false,"BLOCKED","SHOT02","PREDECESSOR_MEDIA_AND_CONTINUITY_NOT_VERIFIED");
        expect("EP008",2,List.of(),false,false,false,"PLAN_REVIEW_ONLY","SHOT01","ATOMIC_QUEUE_ADMISSION_AND_DIRECTOR_CPU_APPROVAL_REQUIRED");
        System.out.println("RESULT: "+passed+" passed; 0 failed. Pure selection only; no admission/queue side effects.");
    }
}
