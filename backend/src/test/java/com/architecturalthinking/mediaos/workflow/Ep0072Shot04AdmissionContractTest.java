package com.architecturalthinking.mediaos.workflow;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
class Ep0072Shot04AdmissionContractTest {
 @Test void dedicatedPrivateRouteAndScope() throws Exception {
   var root=Path.of("src/main/java/com/architecturalthinking/mediaos");
   var render=Files.readString(root.resolve("remotion/RemotionRenderController.java"));
   var claim=Files.readString(root.resolve("remotion/RemotionCpuWorkerController.java"));
   var preflight=Files.readString(root.resolve("system/GlobalCreationPreflightFilter.java"));
   var routes=Files.readString(root.resolve("system/WorkloadRoute.java"));
   assertTrue(render.contains("ensureVerifiedEp0072Shot04Preview"));
   assertTrue(render.contains("\"EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL\".equals(artifact.compositionId())"));
   assertTrue(claim.contains(":targetComposition='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL'"));
   assertTrue(claim.contains("SHOTS_SHOT04_EP0072_RENDER"));
   assertTrue(claim.contains("28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239"));
   assertTrue(preflight.contains("isVerifiedEp0072Shot04WorkerContinuation"));
   assertTrue(routes.contains("/ep0072-shot04-selected-voice"));
   assertTrue(routes.contains("/ep0072-shot04-previous-video"));
 }
}
