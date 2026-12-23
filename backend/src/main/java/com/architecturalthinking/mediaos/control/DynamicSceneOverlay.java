package com.architecturalthinking.mediaos.control;

import java.util.*;
import java.util.function.Function;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Exact, cumulative visual overlay on a deployed, immutable library/runtime. */
final class DynamicSceneOverlay {
    private static final String DIR="remotion-engine/src/episodes/ep0072/";
    static final String WRAPPER=DIR+"Shot04GeneratedScene.tsx",VISUAL=DIR+"Shot04CreativeVisual.tsx";
    private DynamicSceneOverlay(){}
    static boolean path(String p){
        return WRAPPER.equals(p)||VISUAL.equals(p)||p.matches("remotion-engine/src/episodes/ep0072/shot04-creative/[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*\\.(ts|tsx)");
    }
    static List<Change> prepare(Map<String,String> root,Map<String,String> runtime,Map<String,String> scene,
            Function<String,ControlGitHubService.SourceFile> reader){
        var all=new TreeSet<String>();all.addAll(root.keySet());all.addAll(runtime.keySet());all.addAll(scene.keySet());
        var out=new ArrayList<Change>();
        for(String p:all){
            if((p.startsWith("remotion-engine/src/")||p.equals("remotion-engine/package.json")||p.equals("remotion-engine/package-lock.json"))
                &&!Objects.equals(root.get(p),runtime.get(p)))
                throw new IllegalArgumentException("Dynamic runtime library drift");
            if(Objects.equals(root.get(p),scene.get(p)))continue;
            if(!path(p)||!normalBlob(scene.get(p))||(root.containsKey(p)&&!normalBlob(root.get(p)))||out.size()>=12)
                throw new IllegalArgumentException("Dynamic candidate outside visual scope");
            var file=reader.apply(p);
            if(file==null||!p.equals(file.path())||!Objects.equals(blob(scene.get(p)),file.blobSha())||
                    !file.blobSha().equals(ControlGitHubScope.blobSha(file.content())))
                throw new IllegalArgumentException("Dynamic candidate blob mismatch");
            out.add(new Change(SceneCodingPolicy.ROLE,p,file.content(),blob(root.get(p))));
        }
        var result=SceneCodingPolicy.checkedCandidate(out,root);
        if(result.stream().noneMatch(c->WRAPPER.equals(c.path()))||result.stream().noneMatch(c->VISUAL.equals(c.path())))
            throw new IllegalArgumentException("Dynamic candidate must retain visual envelope");
        var wrapper=result.stream().filter(c->WRAPPER.equals(c.path())).findFirst().orElseThrow();
        var visual=result.stream().filter(c->VISUAL.equals(c.path())).findFirst().orElseThrow();
        if(!normalBlob(root.get(WRAPPER))||!SceneCreativeContract.wrapper().equals(wrapper.content())
                ||!visual.content().contains("export function Shot04CreativeVisual")
                ||!visual.content().contains("@remotion/three")||!visual.content().contains("<ThreeCanvas"))
            throw new IllegalArgumentException("Dynamic production envelope changed");
        return result;
    }
}
