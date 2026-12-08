package com.architecturalthinking.mediaos.workflow;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** Read-only planning result. It cannot authorize CPU, TTS, code, approval or publishing. */
public final class ScenePlanPreview {
    private ScenePlanPreview() {}
    public record Reference(String commit, String catalogSha256, String dependencySha256) {}
    public record Result(String status, Plan plan, String previewSha256, List<String> blockers,
                         boolean canQueueRender, boolean canDispatchAi) {}
    public static Result blocked(String blocker) {
        return new Result("BLOCKED",null,null,List.of(blocker),false,false);
    }

    /** Inputs must originate from a single owner-scoped read-only snapshot, not request JSON. */
    public static Result prepare(UUID packageId, String packageSourceSha256, SceneSpec spec,
                                 VerifiedInputs inputs, Reference reference, boolean locked,
                                 boolean selectedVoiceMetadataMatches, AssetResolver resolver) {
        if (packageId == null || !SceneSpecIntake.sha(packageSourceSha256) || inputs == null)
            return blocked("PACKAGE_SOURCE_IDENTITY_MISSING");
        if (!SceneSpecIntake.eligibleEpisode(inputs.episodeKey())) return blocked("PROTECTED_EPISODE");
        if (locked) return blocked("PROTECTED_SHOT_OR_FILM_LOCK");
        if (!"SHOT01".equals(inputs.shotKey())) return blocked("PREDECESSOR_CONTINUITY_NOT_IMPLEMENTED");
        if (spec == null) return blocked("NO_TYPED_SCENE_SPEC");
        if (spec.selectedPrototypeSha256() == null) return blocked("PROTOTYPE_SELECTION_NOT_RECORDED");
        if (!selectedVoiceMetadataMatches) return blocked("CURRENT_VOICE_RECEIPT_NOT_VERIFIED");
        if (reference == null || reference.commit() == null || !reference.commit().matches("[a-f0-9]{40}")
                || !SceneSpecIntake.sha(reference.catalogSha256()) || !SceneSpecIntake.sha(reference.dependencySha256())
                || !Objects.equals(reference.dependencySha256(),inputs.rendererDependencySha256()))
            return blocked("EXACT_REFERENCE_SOURCE_NOT_VERIFIED");
        Plan plan;
        try { plan = new DeterministicScenePlanner().compile(spec,inputs,resolver); }
        catch (IllegalArgumentException ex) { return blocked("UNSUPPORTED_OR_INVALID_SCENE_PLAN"); }
        // Fixed-width values, explicit domain, exact immutable source. Do not mix in other SHOT voice state.
        String fingerprint = sha256("mediaos.scene-preview.v1|" + packageId + "|" + packageSourceSha256
                + "|" + reference.commit() + "|" + reference.catalogSha256() + "|"
                + reference.dependencySha256() + "|" + plan.fingerprint());
        return new Result("PLAN_PREVIEW_ONLY",plan,fingerprint,List.of(
                "PROTOTYPE_IMAGES_AND_DIRECTOR_SELECTION_NOT_INDEPENDENTLY_VERIFIED",
                "AUDIO_OBJECT_BYTES_NOT_REVERIFIED_IN_PREVIEW",
                "REFERENCE_SOURCE_IS_NOT_DEPLOYED_WORKER_ATTESTATION",
                "NATIVE_REMOTION_ADAPTER_AND_RENDER_ADMISSION_NOT_IMPLEMENTED"),false,false);
    }

    static String sha256(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
