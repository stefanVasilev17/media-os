package com.architecturalthinking.mediaos.remotion;

import java.util.UUID;

/** Isolated pilot only; no authority is derived from a client header. */
final class Ep008PilotClaimPolicy {
    static final String WORKER = "ep008-local-bridge";
    static final String TARGET = "AT-FACTORY-SCENE-PLAN";
    static final String PACKAGE = "cbabd1ba-0dd0-4c53-9b37-3ab75257c27e";
    static final String SOURCE = "08bcdbc5f44724dde08718b5271836c46e11002a0a82003d878b11333eda71dd";
    static final String P3 = "f65afdffe76cf4be269c5d56c2996d56c66006992d45f2aa8f7660cea3923bbe";
    static boolean validRender(String value) {
        try { return UUID.fromString(value).toString().equals(value); }
        catch (RuntimeException ex) { return false; }
    }
    static boolean permits(boolean isolatedMode, String worker, String target, String render) {
        if (!isolatedMode) return !WORKER.equals(worker);
        return WORKER.equals(worker) && TARGET.equals(target) && validRender(render);
    }
    /** Appended to the existing locked SELECT; no client-provided SQL or broadened scope. */
    static String predicate(String render) {
        if (!validRender(render)) throw new IllegalStateException("PILOT_RENDER_ID_REQUIRED");
        return """
          and remotion_render.id='%s'::uuid
          and composition_id='AT-FACTORY-SCENE-PLAN'
          and input_props->>'scope'='ADMITTED_SCENE_PLAN_V1'
          and input_props->>'packageId'='%s'
          and input_props->>'episodeKey'='EP008'
          and input_props->>'shotKey'='SHOT01'
          and input_props->>'sourceSha256'='%s'
          and input_props->>'selectedPrototypeSha256'='%s'
          and case when jsonb_typeof(input_props->'candidatePrototypeSha256s')='array'
              then jsonb_array_length(input_props->'candidatePrototypeSha256s')=3 else false end
          and input_props->'candidatePrototypeSha256s' @> '["f0a8743decae85d69d2ab168757bd9aa788c1afe7711360ff2e8d848e026c20e","8d5de90cd22910231f9c5097f55b718379a3c7ee63998aa84eedaa5a5d8e3eb8","%s"]'::jsonb
          and input_props->'candidatePrototypeSha256s' <@ '["f0a8743decae85d69d2ab168757bd9aa788c1afe7711360ff2e8d848e026c20e","8d5de90cd22910231f9c5097f55b718379a3c7ee63998aa84eedaa5a5d8e3eb8","%s"]'::jsonb
          and exists(select 1 from episode_package_import pilot
             where pilot.id='%s'::uuid and pilot.episode_key='EP008' and pilot.source_sha256='%s'
               and pilot.source_document->'shots'->0->'sceneSpec'->'prototypeSelection'->>'selectedSha256'='%s')
          and not exists(select 1 from remotion_render other
             where other.project_id=remotion_render.project_id and other.id<>remotion_render.id
               and other.status='QUEUED')
          """.formatted(render,PACKAGE,SOURCE,P3,P3,P3,PACKAGE,SOURCE,P3);
    }
}
