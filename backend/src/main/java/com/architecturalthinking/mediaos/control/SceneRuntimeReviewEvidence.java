package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Exact, read-only evidence for the V6 trusted runtime, never part of a candidate. */
final class SceneRuntimeReviewEvidence {
    static final List<String> PATHS=List.of(
        "remotion-engine/shot04-plan-visual.tsx",
        "remotion-engine/premium-architecture-v5/Shot04ArchitectureV6.tsx",
        "remotion-engine/premium-architecture-v5/Components.tsx",
        "remotion-engine/premium-architecture-v5/Lighting.tsx");
    private SceneRuntimeReviewEvidence(){}
    static List<Map<String,Object>> verified(String runtimeCommit,Map<String,String> tree,List<ControlGitHubService.SourceFile> files){
        if(!ReviewedSceneSourcePin.sha(runtimeCommit)||files.size()!=PATHS.size())
            throw new IllegalArgumentException("Incomplete trusted runtime review evidence");
        var byPath=new LinkedHashMap<String,ControlGitHubService.SourceFile>();
        for(var f:files){
            if(!PATHS.contains(f.path())||!normalBlob(tree.get(f.path()))
                ||!Objects.equals(blob(tree.get(f.path())),f.blobSha())
                ||!f.blobSha().equals(ControlGitHubScope.blobSha(f.content()))
                ||ControlAutonomousService.containsCredential(f.content())
                ||byPath.putIfAbsent(f.path(),f)!=null)
                throw new IllegalArgumentException("Trusted runtime source digest or scope mismatch");
        }
        var result=new ArrayList<Map<String,Object>>();
        for(String path:PATHS){
            var f=byPath.get(path);
            if(f==null)throw new IllegalArgumentException("Missing trusted runtime source");
            result.add(Map.of("runtimeCommit",runtimeCommit,"path",path,"blob",f.blobSha(),"source",f.content(),"truncated",false));
        }
        return List.copyOf(result);
    }
}
