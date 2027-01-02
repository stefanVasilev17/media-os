package com.architecturalthinking.mediaos.workflow;
import com.architecturalthinking.mediaos.system.WorkloadRoute;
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
   assertTrue(render.contains("ensureVerifiedEp0072Shot04Preview"));
   assertTrue(render.contains("\"EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL\".equals(artifact.compositionId())"));
   assertTrue(claim.contains(":targetComposition='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL'"));
   assertTrue(claim.contains("SHOTS_SHOT04_EP0072_RENDER"));
   assertTrue(claim.contains("28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239"));
   assertTrue(preflight.contains("isVerifiedEp0072Shot04WorkerContinuation"));
   var worker="/api/v1/remotion/renders/worker/9dac04aa-6177-4a24-8f82-3b76d9242c68/ep0072-shot04-";
   assertNotNull(WorkloadRoute.resolve("GET",worker+"selected-voice"));
   assertNotNull(WorkloadRoute.resolve("GET",worker+"previous-video"));
 }
}
