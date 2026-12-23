package com.architecturalthinking.mediaos.control;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class RecoveryReviewScopeTest {
 @Test void exactTwoNormalBlobsOnly(){
   var paths=ControlAutonomousService.RECOVERY_PATHS.stream().sorted().toList();
   String a="100644:blob:"+"a".repeat(40),b="100644:blob:"+"b".repeat(40);
   var before=Map.of(paths.get(0),a,"protected",a);
   var after=new HashMap<>(Map.of(paths.get(0),b,paths.get(1),b,"protected",a));
   assertDoesNotThrow(()->ControlAutonomousService.verifyRecoveryDiff(before,after));
   after.put("protected",b);
   assertThrows(RuntimeException.class,()->ControlAutonomousService.verifyRecoveryDiff(before,after));
   after.put("protected",a);after.put(paths.get(1),"100755:blob:"+"b".repeat(40));
   assertThrows(RuntimeException.class,()->ControlAutonomousService.verifyRecoveryDiff(before,after));
 }
 @Test void flashCapMatchesPolicy(){
   assertEquals(ControlAutonomousService.RECOVERY_CAP,
      com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.cap(
      com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH,
      com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.MAX_OUTPUT));
 }
 @Test void receiptMustBeExactAndSettled(){
   var steps=new ArrayList<ControlAutonomousService.Step>();
   long[] charges={32755,25845,14635,11692,24475,18247};
   for(int i=0;i<6;i++)steps.add(new ControlAutonomousService.Step(i+1,i==5?"review":"remotion-engineering",i==5?"UNCERTAIN":"COMPLETE",1417321L,charges[i],"SETTLED"));
   var receipt=new ControlAutonomousService.Recovery(ControlAutonomousService.RECOVERY_RUN,ControlAutonomousService.RECOVERY_HISTORICAL_BASE,
      "UNCERTAIN","SETTLED",127649,0,ControlAutonomousService.RECOVERY_DIGEST,false,List.of(),steps);
   assertDoesNotThrow(()->ControlAutonomousService.verifyRecoveryReceipt(receipt,6));
   assertEquals(RecoveryReviewAdmission.Stage.HISTORICAL_RECEIPT,assertThrows(RecoveryReviewAdmission.Failure.class,
      ()->ControlAutonomousService.verifyRecoveryReceipt(receipt,5)).stage());
   steps.set(5,new ControlAutonomousService.Step(6,"review","UNCERTAIN",1417321L,18247L,"UNCERTAIN"));
   assertThrows(RecoveryReviewAdmission.Failure.class,()->ControlAutonomousService.verifyRecoveryReceipt(receipt,6));
 }
 @Test void backendOnlyChangesAllowedButRemotionChangesRejected(){
   String a="100644:blob:"+"a".repeat(40),b="100644:blob:"+"b".repeat(40);
   var before=Map.of("remotion-engine/src/contract.ts",a,"backend/src/main/A.java",a);
   assertDoesNotThrow(()->ControlAutonomousService.verifyRecoveryBase(before,Map.of("remotion-engine/src/contract.ts",a,"backend/src/main/A.java",b)));
   assertEquals(RecoveryReviewAdmission.Stage.REMOTION_BASE,assertThrows(RecoveryReviewAdmission.Failure.class,
      ()->ControlAutonomousService.verifyRecoveryBase(before,Map.of("remotion-engine/src/contract.ts",b))).stage());
 }
 @Test void exactCandidateBytesAndOriginalBlobBinding(){
   var paths=ControlAutonomousService.RECOVERY_PATHS.stream().sorted().toList();
   String original="export const before = true;\n",a="export const a = true;\n",b="export const b = true;\n";
   String originalBlob=ControlGitHubScope.blobSha(original),ha=ControlGitHubScope.blobSha(a),hb=ControlGitHubScope.blobSha(b);
   var before=Map.of(paths.get(1),"100644:blob:"+originalBlob);
   var after=Map.of(paths.get(0),"100644:blob:"+ha,paths.get(1),"100644:blob:"+hb);
   var f1=new ControlGitHubService.SourceFile(paths.get(0),ha,a);
   var f2=new ControlGitHubService.SourceFile(paths.get(1),hb,b);
   var candidate=ControlAutonomousService.recoveryCandidate(before,after,List.of(f2,f1));
   assertEquals(paths,candidate.stream().map(ControlAutonomousPolicy.Change::path).toList());
   assertNull(candidate.get(0).originalBlob());assertEquals(originalBlob,candidate.get(1).originalBlob());
   assertThrows(RecoveryReviewAdmission.Failure.class,()->ControlAutonomousService.recoveryCandidate(before,after,List.of(f1)));
   assertThrows(RecoveryReviewAdmission.Failure.class,()->ControlAutonomousService.recoveryCandidate(before,after,List.of(f1,f1)));
   assertThrows(RecoveryReviewAdmission.Failure.class,()->ControlAutonomousService.recoveryCandidate(before,after,List.of(f1,new ControlGitHubService.SourceFile(paths.get(1),hb,a))));
 }
 @Test void diagnosticIsBoundedAndDoesNotExposeUpstreamReason(){
   var failure=assertThrows(RecoveryReviewAdmission.Failure.class,()->RecoveryReviewAdmission.check(RecoveryReviewAdmission.Stage.GITHUB_TREE,()->{
       throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"private upstream content");
   }));
   var controller=new ControlAutonomousController(null,null,null);
   var response=controller.failure(failure);
   assertEquals(409,response.getStatusCode().value());
   assertEquals("GITHUB_TREE",response.getBody().get("stage"));
   assertFalse(response.getBody().toString().contains("private upstream"));
 }
 @Test void recoveryRouteIsFlashEvenForLargePrompt(){
   var selected=ControlAutonomousService.recoverySelection("a".repeat(30000));
   assertEquals(com.architecturalthinking.mediaos.ai.EngineeringDailyPolicy.FLASH,selected.model());
   assertTrue(selected.cap()<=ControlAutonomousService.RECOVERY_CAP);
   assertThrows(RecoveryReviewAdmission.Failure.class,()->ControlAutonomousService.recoverySelection("a".repeat(97000)));
 }
}
