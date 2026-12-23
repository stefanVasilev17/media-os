package com.architecturalthinking.mediaos.control;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.function.Supplier;

/** Fixed diagnostic identifiers only. Never return SQL, source, credentials or upstream bodies. */
final class RecoveryReviewAdmission {
    private RecoveryReviewAdmission(){}
    enum Stage {
        AUDIT, PAID_POLICY, REQUEST_IDENTITY, SOURCE_PIN, HISTORICAL_RECEIPT, SCENE_SNAPSHOT,
        GITHUB_PARENT, GITHUB_TREE, REMOTION_BASE, CANDIDATE_BYTES, REVIEW_CONTRACT,
        PREVIEW_AUTHORIZATION, COST_CONSENT, START_AUTHORIZATION, HISTORICAL_RETIREMENT,
        RUN_ADMISSION, REVISION_ADMISSION
    }
    static final class Failure extends ResponseStatusException {
        private final Stage stage;
        Failure(Stage stage,org.springframework.http.HttpStatusCode status){
            super(status,"Recovery review blocked: "+stage.name());this.stage=stage;
        }
        Stage stage(){return stage;}
    }
    static void require(boolean valid,Stage stage){
        if(!valid)throw new Failure(stage,HttpStatus.CONFLICT);
    }
    static <T> T check(Stage stage,Supplier<T> operation){
        try{return operation.get();}
        catch(Failure e){throw e;}
        catch(ResponseStatusException e){throw new Failure(stage,e.getStatusCode());}
        catch(IllegalArgumentException e){throw new Failure(stage,HttpStatus.CONFLICT);}
        catch(RuntimeException e){throw new Failure(stage,HttpStatus.SERVICE_UNAVAILABLE);}
    }
    static void check(Stage stage,Runnable operation){
        check(stage,()->{operation.run();return Boolean.TRUE;});
    }
}
