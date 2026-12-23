package com.architecturalthinking.mediaos.control;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.function.Supplier;

/** Fixed, non-sensitive admission codes. Never expose upstream errors, SQL or credentials. */
final class RecoveryReviewAdmission {
    enum Stage { AUDIT, PAID_AI_POLICY, REQUEST_IDENTITY, SOURCE_AVAILABILITY, HISTORICAL_RECOVERY,
        HISTORICAL_SETTLEMENT, SCENE_SNAPSHOT, PINNED_ROOT, CANDIDATE_ANCESTRY, EXACT_DIFF, REMOTION_BASE,
        SOURCE_READ, CANDIDATE_SCOPE, PRODUCTION_CONTRACT, PREVIEW_AUTHORIZATION, START_AUTHORIZATION }
    static final class Rejected extends ResponseStatusException {
        private final Stage stage;
        Rejected(Stage stage,HttpStatus status){
            super(status,"Recovery review admission rejected.");
            this.stage=stage;
        }
        String code(){return "RECOVERY_"+stage.name();}
    }
    private RecoveryReviewAdmission(){}
    static <T> T check(Stage stage,Supplier<T> operation){
        try{return operation.get();}
        catch(Rejected e){throw e;}
        catch(ResponseStatusException e){
            var status=HttpStatus.resolve(e.getStatusCode().value());
            throw new Rejected(stage,status==null?HttpStatus.CONFLICT:status);
        }
        catch(IllegalArgumentException e){throw new Rejected(stage,HttpStatus.CONFLICT);}
    }
    static void require(Stage stage,boolean condition){
        if(!condition)throw new Rejected(stage,HttpStatus.CONFLICT);
    }
}
