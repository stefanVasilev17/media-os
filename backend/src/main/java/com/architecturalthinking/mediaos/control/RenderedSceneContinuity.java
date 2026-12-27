package com.architecturalthinking.mediaos.control;

/** Fail-closed compatibility for the audited EX01 renderer transition.
 * These are Git subtree identities, not mutable refs or a general renderer bypass.
 * A further Remotion change requires a new compatibility review.
 */
final class RenderedSceneContinuity {
    static final String PRE_EX01="4e808d6b07fb387c1fcacf09d3a8b0cb006bc5f4";
    static final String EX01="131948cfc14f890c12dca0a7a85895c314156c13";
    private RenderedSceneContinuity(){}
    static boolean compatible(String renderedRuntime,String currentRuntime){
        return renderedRuntime!=null&&currentRuntime!=null
            &&renderedRuntime.matches("[0-9a-f]{40}")&&currentRuntime.matches("[0-9a-f]{40}")
            &&(renderedRuntime.equals(currentRuntime)||(PRE_EX01.equals(renderedRuntime)&&EX01.equals(currentRuntime)));
    }
    static boolean boundedGrant(int calls,long micros){return calls==3&&micros>0&&micros<=1_000_000L;}
}
