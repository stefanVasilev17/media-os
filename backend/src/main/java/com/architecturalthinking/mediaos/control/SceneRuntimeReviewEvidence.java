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
    static final List<String> REFERENCE_PATHS=List.of(
        "remotion-engine/shot04-plan-visual.tsx",
        "remotion-engine/premium-reference-v7/Shot04ReferenceArchitecture.tsx",
        "remotion-engine/premium-architecture-v3/choreography.mjs",
        "remotion-engine/src/episodes/ep0072/shot04Timing.ts",
        "remotion-engine/src/episodes/ep0072/shot04Architecture.ts",
        "remotion-engine/shot04-plan-entry.tsx");
    static final List<String> SIMPLE_PROOF_PATHS=REFERENCE_PATHS.stream().map(p->p.equals("remotion-engine/premium-reference-v7/Shot04ReferenceArchitecture.tsx")?"remotion-engine/premium-reference-v8/Shot04SimpleProof.tsx":p).toList();
    static boolean allowed(String path){return PATHS.contains(path)||REFERENCE_PATHS.contains(path)||SIMPLE_PROOF_PATHS.contains(path);}
    static List<Map<String,Object>> verifiedSimpleProof(String runtimeCommit,Map<String,String> tree,List<ControlGitHubService.SourceFile> files){return verifiedPaths(runtimeCommit,tree,files,SIMPLE_PROOF_PATHS);}
    private SceneRuntimeReviewEvidence(){}
    static List<Map<String,Object>> verified(String runtimeCommit,Map<String,String> tree,List<ControlGitHubService.SourceFile> files){
        return verifiedPaths(runtimeCommit,tree,files,PATHS);
    }
    static List<Map<String,Object>> verifiedReference(String runtimeCommit,Map<String,String> tree,List<ControlGitHubService.SourceFile> files){
        return verifiedPaths(runtimeCommit,tree,files,REFERENCE_PATHS);
    }
    private static List<Map<String,Object>> verifiedPaths(String runtimeCommit,Map<String,String> tree,List<ControlGitHubService.SourceFile> files,List<String> paths){
        if(!ReviewedSceneSourcePin.sha(runtimeCommit)||files.size()!=paths.size())
            throw new IllegalArgumentException("Incomplete trusted runtime review evidence");
        var byPath=new LinkedHashMap<String,ControlGitHubService.SourceFile>();
        for(var f:files){
            if(!paths.contains(f.path())||!normalBlob(tree.get(f.path()))
                ||!Objects.equals(blob(tree.get(f.path())),f.blobSha())
                ||!f.blobSha().equals(ControlGitHubScope.blobSha(f.content()))
                ||ControlAutonomousService.containsCredential(f.content())
                ||byPath.putIfAbsent(f.path(),f)!=null)
                throw new IllegalArgumentException("Trusted runtime source digest or scope mismatch");
        }
        var result=new ArrayList<Map<String,Object>>();
        for(String path:paths){
            var f=byPath.get(path);
            if(f==null)throw new IllegalArgumentException("Missing trusted runtime source");
            result.add(Map.of("runtimeCommit",runtimeCommit,"path",path,"blob",f.blobSha(),"source",f.content(),"truncated",false));
        }
        return List.copyOf(result);
    }
}
