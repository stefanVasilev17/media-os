package com.architecturalthinking.mediaos.control;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static com.architecturalthinking.mediaos.control.ControlAutonomousPolicy.*;

/** Creative intent is separate from the trusted production envelope. */
final class SceneCreativeContract {
    enum Mode {PATCH, REDESIGN, REBUILD}
    private static final String SCENE="remotion-engine/src/episodes/ep0072/Shot04GeneratedScene.tsx";
    private static final String VISUAL="remotion-engine/src/episodes/ep0072/Shot04CreativeVisual.tsx";
    private static final String MARKER="export function Shot04GeneratedScene(props:Props)";
    private final String original;
    private SceneCreativeContract(String original){this.original=original;}

    static Mode mode(String instruction){
        String text=instruction.toLowerCase(Locale.ROOT);
        if(text.matches("(?s).*(start over|from scratch|rebuild|rewrite (the |this )?(entire |whole )?scene|entirely new|от нулата|изцяло нов).*"))return Mode.REBUILD;
        if(text.matches("(?s).*(redesign|replace (the |this )?diagram|change (the |this )?diagram generally|overhaul|генералн|изцяло.*диаграм).*"))return Mode.REDESIGN;
        return Mode.PATCH;
    }
    static SceneCreativeContract forScene(String ep,String shot,List<ControlGitHubService.SourceFile> files){
        if("EP0072".equalsIgnoreCase(ep)&&"SHOT04".equalsIgnoreCase(shot)){
            for(var f:files)if(SCENE.equals(f.path())&&f.content().contains(MARKER)&&f.content().contains("requireProps(props,"))
                return new SceneCreativeContract(f.content());
        }
        return new SceneCreativeContract(null);
    }
    static boolean contractEvidence(String path){
        return path.equals(SCENE)||path.equals(VISUAL)||path.endsWith("/shot04Timing.ts")
                ||path.endsWith("/ATPremiumPaymentAssetsV4.tsx")||path.endsWith("/cinematic-v4/Asset.tsx")
                ||path.endsWith("/cinematic-v4/catalog.ts")||path.endsWith("/shot04Architecture.ts")
                ||path.endsWith("/ATPremiumTypographyGate.tsx");
    }
    boolean planMode(){return original!=null;}
    String instructions(){
        if(original==null)return "Preserve the registered public component signature, approved timing, input validation and predecessor continuity. Visual similarity is not required.";
        return """
            For a visual correction, create or edit Shot04CreativeVisual.tsx in the same episode directory.\n            For additional authored Three.js components use shot04-creative/ within that directory; reuse shared assets read-only.
            Export function Shot04CreativeVisual({frame,s}:{frame:number;s:ReturnType<typeof shot04State>}).
            Import shot04State as a type dependency from ./shot04Timing. Use @remotion/three ThreeCanvas for 3D, not an independent Canvas.
            The creative component owns the entire diagram, camera, lighting, typography and visual animation.
            Java generates the registered wrapper and supplies the real frame and approved phase state.
            Do not edit the registered Shot04GeneratedScene.tsx directly when creating the creative component.
            Do not add audio or independently change timing or predecessor logic.
            Local patches to the existing registered scene remain supported only if its production envelope remains intact.
            """;
    }
    JsonNode integrate(JsonNode changes){
        if(original==null||!changes.isArray())return changes;
        boolean creative=false;
        for(var n:changes)if(VISUAL.equals(n.path("path").asText()))creative=true;
        if(!creative)return changes;
        var out=JSON.createArrayNode();
        for(var n:changes){
            if(SCENE.equals(n.path("path").asText()))throw new IllegalArgumentException("Java owns the registered wrapper for creative replacement");
            out.add(n);
        }
        if(!wrapper().equals(original))out.add(JSON.valueToTree(Map.of("op","edit","path",SCENE,"content",wrapper())));
        return out;
    }
    String wrapper(){
        return """
            import React from 'react';
            import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
            import {COMPOSITION,HOLD,requireProps,shot04State,type Props} from './shot04Timing';
            import {Shot04CreativeVisual} from './Shot04CreativeVisual';
            export {COMPOSITION as EP0072_SHOT04_COMPOSITION};
            export function Shot04GeneratedScene(props:Props){
             const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot04State(frame,t);
             if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;
             return <AbsoluteFill>
              <Shot04CreativeVisual frame={frame} s={s}/>
              {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
             </AbsoluteFill>;
            }
            """;
    }
    void validateRecovery(List<Change> candidate){
        if(original==null)throw new IllegalArgumentException("Recovery requires the registered SHOT04 production envelope");
        validate(candidate);
    }
    void validate(List<Change> candidate){
        if(original==null)return;
        var scene=candidate.stream().filter(c->SCENE.equals(c.path())).findFirst();
        var visual=candidate.stream().filter(c->VISUAL.equals(c.path())).findFirst();
        if(visual.isPresent()){
            String code=visual.get().content();
            if(ScenePlanPolicy.envelope(code)){
                ScenePlanPolicy.requireSource(code);
                if(scene.isEmpty()?!wrapper().equals(original):!wrapper().equals(scene.get().content()))throw new IllegalArgumentException("Plan requires exact generated wrapper");
                return;
            }
            if(code==null||!code.contains("export function Shot04CreativeVisual")||!code.contains("@remotion/three")
                    ||!code.contains("<ThreeCanvas")||(scene.isEmpty()?!wrapper().equals(original):!wrapper().equals(scene.get().content())))
                throw new IllegalArgumentException("Creative replacement requires the generated wrapper and a ThreeCanvas visual export");
        }else if(scene.isPresent()){
            String code=scene.get().content();
            if(code==null||!code.contains(MARKER)||!code.contains("requireProps(props,v.durationInFrames,v.fps,v.width,v.height)")
                    ||!code.contains("shot04State(frame,t)")||!code.contains("if(frame<HOLD)")||!code.contains("s.predecessorOpacity")
                    ||!code.contains("props.previousLastFrameDataUri")||!code.contains("EP0072_SHOT04_COMPOSITION")
                    ||!code.contains("@remotion/three")||!code.contains("<ThreeCanvas"))
                throw new IllegalArgumentException("Use the creative visual replacement interface rather than removing the production envelope");
        }
    }
}
