package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.AiRuntimePolicyService;
import com.architecturalthinking.mediaos.system.AiSpendGuardAspect;
import com.architecturalthinking.mediaos.system.AiUsageCapture;
import com.architecturalthinking.mediaos.system.PreviewAuthorizationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/shot-revisions/{shotKey}")
public class ShotRevisionAgentController {
    private static final String OPERATION = "SHOT_REVISION_REVISE";
    private final ShotRevisionService revisions;
    private final EpisodeWorkspaceService episodes;
    private final ShotRevisionAiClient ai;
    private final AiRuntimePolicyService policy;
    private final PreviewAuthorizationService authorizations;
    private final ShotQualityGateService quality;
    private final ShotPromptContextService firstPass;

    public ShotRevisionAgentController(ShotRevisionService revisions, EpisodeWorkspaceService episodes,
                                       ShotRevisionAiClient ai, AiRuntimePolicyService policy,
                                       PreviewAuthorizationService authorizations, ShotQualityGateService quality,
                                       ShotPromptContextService firstPass) {
        this.revisions = revisions;
        this.episodes = episodes;
        this.ai = ai;
        this.policy = policy;
        this.authorizations = authorizations;
        this.quality = quality;
        this.firstPass = firstPass;
    }

    public record ChatRequest(@NotBlank @Size(max=6000) String message) {}
    public record DraftRequest(@NotNull @Min(0) Integer expectedRevision,
                               @NotBlank @Size(max=16000) String narration,
                               @Size(max=1200) String voiceDirection,
                               @Size(max=12000) String visualDirection,
                               @Size(max=2000) String changeSummary) {}
    public record LockRequest(@NotNull @Min(1) Integer expectedRevision,
                              @NotBlank String decision,
                              @NotBlank @Size(min=10,max=1500) String directorNote) {}
    public record AiRequest(@NotNull @Min(0) Integer expectedRevision,
                            @NotBlank @Size(max=6000) String message,
                            boolean aiEnabled) {}

    @GetMapping
    public Map<String, Object> state(@PathVariable UUID episodeId, @PathVariable String shotKey) {
        boolean deepSeek = episodes.requireRevisionDirectorIfApplicable(episodeId);
        return chatState(episodeId, shotKey, deepSeek);
    }

    private Map<String, Object> chatState(UUID episodeId, String shotKey, boolean deepSeek) {
        Map<String, Object> result = new LinkedHashMap<>(revisions.state(episodeId, shotKey));
        result.put("writesEnabled", episodes.writesEnabled());
        result.put("paidAiEnabled", deepSeek ? policy.shotRevisionPaidAiEnabled() : policy.paidAiEnabled());
        result.put("aiConfigured", ai.configured(deepSeek));
        result.put("aiModel", ai.model(deepSeek));
        result.put("qualityRuleFingerprint", quality.fingerprint(episodeId));
        return result;
    }

    @PostMapping("/messages")
    public Map<String, Object> manualMessage(@PathVariable UUID episodeId,
                                              @PathVariable String shotKey,
                                              @Valid @RequestBody ChatRequest request) {
        boolean deepSeek = episodes.requireRevisionDirectorIfApplicable(episodeId);
        requireWrites();
        revisions.message(episodeId, shotKey, request.message());
        return chatState(episodeId, shotKey, deepSeek);
    }

    @PutMapping("/draft")
    public Map<String, Object> saveDraft(@PathVariable UUID episodeId, @PathVariable String shotKey,
                                         @Valid @RequestBody DraftRequest request) {
        boolean deepSeek = episodes.requireRevisionDirectorIfApplicable(episodeId);
        requireWrites();
        revisions.saveDraft(episodeId, shotKey, request.expectedRevision(),
                request.narration(), request.voiceDirection(), request.visualDirection(),
                request.changeSummary());
        return chatState(episodeId, shotKey, deepSeek);
    }

    @PostMapping("/director-lock")
    public Map<String, Object> lock(@PathVariable UUID episodeId, @PathVariable String shotKey,
                                    @Valid @RequestBody LockRequest request) {
        boolean deepSeek = episodes.requireRevisionDirectorIfApplicable(episodeId);
        requireWrites();
        if (!"DIRECTOR_APPROVE".equals(request.decision()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only explicit DIRECTOR_APPROVE may publish the new Voice and Video revision.");
        revisions.lock(episodeId, shotKey, request.expectedRevision(), request.directorNote());
        return chatState(episodeId, shotKey, deepSeek);
    }

    @PostMapping("/ai/preview")
    public Map<String, Object> preview(@PathVariable UUID episodeId, @PathVariable String shotKey,
                                       @Valid @RequestBody AiRequest request) {
        boolean deepSeek = episodes.requireRevisionDirectorIfApplicable(episodeId);
        requireWrites();
        checkAiOn(request.aiEnabled(), deepSeek);
        ShotRevisionService.Context context = verifyRevision(episodeId, shotKey, request.expectedRevision());
        var selected = context.draft() != null ? context.draft() : context.approved();
        String currentNarration = selected == null ? context.originalNarration() : selected.narration();
        var packaged = firstPass.prepare(episodeId, shotKey, request.message(), currentNarration);
        var plan = revisionPlan(episodeId, shotKey);
        if (deepSeek && plan == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "A draft episode with a locked Visual Plan is required.");
        String snapshotFingerprint = snapshotFingerprint(episodeId, packaged.fingerprint(), plan) + (deepSeek ? ai.binding() : "");
        String payload = previewPayload(episodeId, shotKey, request.expectedRevision(),
                context.scriptRevision(), request.message(), snapshotFingerprint);
        var authorization = authorizations.issue(OPERATION, payload);
        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("canRun", true);
        if (plan != null) preview.put("visualPlanRevision", plan.revision());
        preview.put("model", ai.model(deepSeek));
        if (deepSeek) preview.put("maxChargeMicros", ai.maximum());
        preview.put("estimatedMaxOutputTokens", 5500);
        preview.put("zeroTokenPreview", true);
        preview.put("requiresExplicitApproval", true);
        preview.put("authorizationToken", authorization.token().toString());
        preview.put("authorizationExpiresAt", authorization.expiresAt().toString());
        preview.put("canonicalPolicyVersion", packaged.policyVersion());
        preview.put("mandatoryRulesIncluded", packaged.mandatoryRuleCount());
        preview.put("additionalRulesIncluded", packaged.optionalRuleCount());
        preview.put("ruleContextCharacters", packaged.promptCharacters());
        preview.put("contextFingerprint", packaged.fingerprint());
        preview.put("ruleIds", packaged.memoryRuleIds());
        return preview;
    }

    @PostMapping("/ai/run")
    public Map<String, Object> run(@PathVariable UUID episodeId, @PathVariable String shotKey,
                                   @Valid @RequestBody AiRequest request, HttpServletRequest http) {
        boolean deepSeek = episodes.requireRevisionDirectorIfApplicable(episodeId);
        requireWrites();
        checkAiOn(request.aiEnabled(), deepSeek);
        if (!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?, ?> audit)
                || !(audit.get("auditId") instanceof UUID))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited production preflight required.");
        ShotRevisionService.Context context = verifyRevision(episodeId, shotKey, request.expectedRevision());
        var base = context.draft() != null ? context.draft() : context.approved();
        String narration = base == null ? context.originalNarration() : base.narration();
        var packaged = firstPass.prepare(episodeId, shotKey, request.message(), narration);
        var plan = revisionPlan(episodeId, shotKey);
        if (deepSeek && plan == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "A draft episode with a locked Visual Plan is required.");
        String snapshotFingerprint = snapshotFingerprint(episodeId, packaged.fingerprint(), plan) + (deepSeek ? ai.binding() : "");
        String token = http.getHeader(AiSpendGuardAspect.PREVIEW_AUTHORIZATION_HEADER);
        if (deepSeek && !String.valueOf(ai.maximum()).equals(http.getHeader("X-MediaOS-AI-Max-Charge-Micros")))
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "Confirm the exact previewed SHOT maximum charge.");
        authorizations.consume(token,
                OPERATION, previewPayload(episodeId, shotKey, request.expectedRevision(),
                        context.scriptRevision(), request.message(), snapshotFingerprint));
        String voice = base == null ? "calm, conversational, confident" : base.voiceDirection();
        String visual = base == null ? "" : base.visualDirection();

        Map<String, Object> promptContext = new LinkedHashMap<>();
        promptContext.put("episodeId", episodeId.toString());
        promptContext.put("shotKey", shotKey);
        promptContext.put("shotTitle", context.title());
        promptContext.put("scriptRevision", context.scriptRevision());
        if (plan != null) {
            promptContext.put("lockedOriginalVisualDirection", plan.direction());
            promptContext.put("lockedVisualPlanRevision", plan.revision());
        }
        promptContext.put("currentNarration", narration);
        promptContext.put("currentVoiceDirection", voice);
        promptContext.put("currentVisualDirection", visual);
        promptContext.put("approvedSource", context.approved() == null ? "ORIGINAL_LOCKED_SCRIPT" : "SHOT_REVISION_LOCK");
        promptContext.put("canonicalPolicyVersion", packaged.policyVersion());
        promptContext.put("appliedProductionMemoryRuleIds", packaged.memoryRuleIds());
        promptContext.put("compiledRuleFingerprint", packaged.fingerprint());
        promptContext.put("sourceRule", "Only this shot may change. Director LOCK is required to publish changes.");
        promptContext.put("deterministicChecks", quality.assertions(episodeId).stream()
                .map(check -> Map.of(
                        "target", check.target(),
                        "predicate", check.predicate(),
                        "literal", check.literalValue()))
                .toList());
        Object existingMessages = revisions.state(episodeId, shotKey).get("messages");
        if (existingMessages instanceof List<?> history) {
            List<Map<String, String>> summary = new java.util.ArrayList<>();
            for (Object item : history.subList(Math.max(0, history.size() - 4), history.size())) {
                if (item instanceof Map<?, ?> msg) {
                    String role = msg.get("sender") == null ? "SYSTEM" : String.valueOf(msg.get("sender"));
                    String text = msg.get("content") == null ? "" : String.valueOf(msg.get("content"));
                    summary.add(Map.of("sender", role, "content",
                            text.length() > 1200 ? text.substring(0, 1200) : text));
                }
            }
            promptContext.put("recentConversation", summary);
        }


        UUID call = policy.beginCall("SHOT_REVISION", OPERATION, ai.model(deepSeek), 5500);
        AiUsageCapture.clear();
        ShotRevisionAiClient.Suggestion suggestion;
        try {
            suggestion = ai.revise(request.message(), promptContext, packaged.appendix()
                    + (plan == null ? "" : "\n\n" + FactoryShotSceneCompiler.FORMAT_INSTRUCTIONS),
                    deepSeek, episodeId, deepSeek ? UUID.fromString(token.trim()) : null, call);
            AiUsageCapture.Usage usage = AiUsageCapture.take();
            if (usage != null) policy.recordUsage(call, usage.inputTokens(), usage.outputTokens(),
                    usage.totalTokens(), usage.cachedInputTokens(), usage.reasoningTokens());
            policy.completeSuccess(call);
        } catch (Exception ex) {
            var billed = AiUsageCapture.take();
            if (billed != null) policy.recordUsage(call, billed.inputTokens(), billed.outputTokens(),
                    billed.totalTokens(), billed.cachedInputTokens(), billed.reasoningTokens());
            policy.completeFailure(call, "SHOT_PROVIDER_FAILURE");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The SHOT revision request failed. No new draft was saved.");
        } finally {
            AiUsageCapture.clear();
        }

        // Deterministic checks cost no further AI tokens. Never persist a failing
        // candidate, and never auto-regenerate with another paid request.
        quality.requirePass(episodeId, suggestion.narration(),
                suggestion.voiceDirection(), suggestion.visualDirection());
        String source = deepSeek ? "DEEPSEEK" : "OPENAI";
        revisions.saveAiDraft(episodeId, shotKey, request.expectedRevision(), suggestion, request.message(), source);
        Map<String, Object> result = chatState(episodeId, shotKey, deepSeek);
        result.put("agentReply", suggestion.reply());
        result.put("directorLocked", false);
        return result;
    }

    private ShotRevisionService.Context verifyRevision(UUID episodeId, String shotKey, int expected) {
        var c = revisions.context(episodeId, shotKey);
        var current = c.draft() != null ? c.draft() : c.approved();
        int actual = current == null ? 0 : current.revision();
        if (actual != expected) throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Shot changed after preview. Refresh before requesting the model.");
        return c;
    }

    private LockedVisualPlan revisionPlan(UUID episodeId, String shotKey) {
        var episode = episodes.episode(episodeId);
        String key = String.valueOf(episode.get("episodeNumber"));
        if (!"DRAFT".equals(episode.get("status")) || !key.matches("EP[0-9]{3}")
                || Integer.parseInt(key.substring(2)) < 9) return null;
        revisions.requirePreviousVideoLocked(episodeId, shotKey);
        revisions.requireVideoUnlocked(episodeId, shotKey);
        return lockedVisualPlan(episodes.stages(episodeId), shotKey);
    }

    private String snapshotFingerprint(UUID episodeId, String ruleFingerprint, LockedVisualPlan plan) {
        return quality.fingerprint(episodeId) + "|" + ruleFingerprint
                + (plan == null ? "" : "|SCENE=" + plan.fingerprint() + "|NATIVE="
                + FactoryShotSceneCompiler.sha256(FactoryShotSceneCompiler.FORMAT_INSTRUCTIONS
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    record LockedVisualPlan(int revision, String direction) {
        String fingerprint() {
            return revision + ":" + FactoryShotSceneCompiler.sha256(direction.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** Same exact SHOT selection and ambiguity rejection for the data-only scene editor. */
    public static String lockedVisualPlanDirection(Object artifact,int revision,String shotKey){
        if(artifact==null)throw new IllegalArgumentException("Locked Visual Plan required");
        return lockedVisualPlan(List.of(Map.of("stageKey","SCENE","status","LOCKED",
            "revision",revision,"artifact",artifact)),shotKey).direction();
    }

    static LockedVisualPlan lockedVisualPlan(List<Map<String, Object>> stages, String shotKey) {
        for (var stage : stages) {
            if (!"SCENE".equals(stage.get("stageKey")) || !"LOCKED".equals(stage.get("status"))) continue;
            if (!(stage.get("revision") instanceof Number rev) || rev.intValue() < 1
                    || !(stage.get("artifact") instanceof Map<?, ?> artifact)
                    || !(artifact.get("shots") instanceof List<?> shots)) break;
            String direction = null;
            for (Object entry : shots) {
                if (!(entry instanceof Map<?, ?> shot)
                        || !shotKey.equals(EpisodeDirectorOverviewController.shotKey(shot.get("shotKey")))) continue;
                if (direction != null || !(shot.get("visualPlanMarkdown") instanceof String text) || text.isBlank())
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "The locked Visual Plan must contain one nonempty plan for this SHOT.");
                direction = text;
            }
            if (direction != null) return new LockedVisualPlan(rev.intValue(), direction);
            break;
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Director LOCK of a Visual Plan containing this SHOT is required before revision.");
    }

    private void requireWrites() {
        if (!episodes.writesEnabled())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Episode-aware Director revisions are disabled until the rollout safety gate is approved.");
    }

    private void checkAiOn(boolean enabled, boolean deepSeek) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.CONFLICT, "AI is OFF for this shot.");
        if (deepSeek) {
            if (!policy.shotRevisionPaidAiEnabled()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Paid SHOT AI is OFF.");
        } else policy.requirePaidAiEnabled("shot revision");
        if (!ai.configured(deepSeek))
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The SHOT AI provider is not configured.");
    }

    static String previewPayload(UUID episode, String shot, int revision, int scriptRevision, String message) {
        return previewPayload(episode, shot, revision, scriptRevision, message, "");
    }

    static String previewPayload(UUID episode, String shot, int revision, int scriptRevision,
                                 String message, String ruleFingerprint) {
        return "EPISODE=" + episode + "|SHOT=" + shot + "|REVISION=" + revision
                + "|SCRIPT=" + scriptRevision + "|RULES=" + ruleFingerprint
                + "|PROMPT=" + message.trim();
    }
}
