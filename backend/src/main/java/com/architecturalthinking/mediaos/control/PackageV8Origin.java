package com.architecturalthinking.mediaos.control;

import com.architecturalthinking.mediaos.workflow.Ep0072Shot04Timing;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Exact, verified historical origin, separate from a mutable production root or model instruction. */
final class PackageV8Origin {
    static final UUID RENDER=UUID.fromString("18fb8b32-b538-40c9-bc83-fb8c79680129");
    static final String SCENE="8ac399b51b60fd32f73b513b9205e73654cd2c9a";
    static final String RUNTIME="815871a5699aef0b10c95bb3d1602860037807ed";
    static final String ROOT="acc104edbf27916034dfa601fe32243f95254bcb";
    static final String PLAN_BLOB="3af5f9543fd6a0409cf491bbc916771e726e59f3";
    static final String RENDERER_PATH="remotion-engine/premium-reference-v8/Shot04SimpleProof.tsx";
    record Receipt(UUID render,UUID release,String root,String scene,String runtime,String payload,String digest,String snapshot,
                   String manifest,int frames){}
    private PackageV8Origin(){}
    private static void require(boolean valid){if(!valid)throw new IllegalArgumentException("Unverified package V8 origin");}
    static JsonNode verifiedPlan(Receipt r,ControlGitHubService github){
        require(r!=null&&RENDER.equals(r.render())&&ROOT.equals(r.root())&&SCENE.equals(r.scene())&&RUNTIME.equals(r.runtime())
            &&r.payload()!=null&&UniversalSceneGraphJson.digest(r.payload()).equals(r.digest()));
        var oldRoot=github.immutableTree(r.root());
        var runtime=github.immutableTree(r.runtime());
        var scene=github.immutableTree(r.scene());
        require(RenderedSceneContinuity.PRE_EX01.equals(github.immutableRemotionTree(r.runtime()))
            &&PackageV8SceneAdapter.RENDERER_BLOB.equals(blob(runtime.get(RENDERER_PATH)))
            &&PLAN_BLOB.equals(blob(scene.get(DynamicSceneOverlay.VISUAL))));
        var receipt=SceneCodingPolicy.readCandidate(r.payload(),oldRoot);
        var expected=DynamicSceneOverlay.prepare(oldRoot,runtime,scene,path->receipt.stream()
            .filter(c->path.equals(c.path())).findFirst()
            .map(c->new ControlGitHubService.SourceFile(path,ControlGitHubScope.blobSha(c.content()),c.content())).orElse(null));
        require(new HashSet<>(receipt).equals(new HashSet<>(expected)));
        var source=expected.stream().filter(c->DynamicSceneOverlay.VISUAL.equals(c.path())).findFirst().orElseThrow().content();
        require(PLAN_BLOB.equals(ControlGitHubScope.blobSha(source)));
        var plan=ScenePlanPolicy.sourcePlan(source);
        require(plan.path("version").asInt()==8&&plan.path("resultWidth").asInt()==360);
        return plan;
    }
    static void requireTiming(Receipt origin,Map<String,Object> inputs,Ep0072Shot04Timing.Timeline timeline){
        try{
            var m=JSON.readTree(origin.manifest());
            require(timeline.durationInFrames()==origin.frames()&&timeline.audioOffsetFrames()==54
                &&m.path("durationInFrames").asInt()==origin.frames()&&m.path("audioOffsetFrames").asInt()==54
                &&Objects.equals(m.path("voiceTakeId").asText(),String.valueOf(inputs.get("voiceTakeId")))
                &&Objects.equals(m.path("audioSha256").asText(),inputs.get("audioSha256"))
                &&m.path("cueFrames").equals(JSON.valueToTree(timeline.cueFrames()))
                &&Ep0072Shot04Timing.PREVIOUS_RENDER.equals(m.path("previousRenderId").asText())
                &&Ep0072Shot04Timing.PREVIOUS_VIDEO_SHA.equals(m.path("previousVideoSha256").asText())
                &&Ep0072Shot04Timing.PREVIOUS_PNG_SHA.equals(m.path("previousPngSha256").asText()));
        }catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalArgumentException("Invalid package origin manifest",e);}
    }
}
