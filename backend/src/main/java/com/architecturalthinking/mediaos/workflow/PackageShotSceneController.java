package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static com.architecturalthinking.mediaos.workflow.PackageShotSceneService.*;

@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots/{shotKey}/scene-chat")
public class PackageShotSceneController {
    private static final String OPERATION="SHOT_REVISION_REVISE";
    private final PackageShotSceneService scenes;
    private final ShotRevisionAiClient ai;
    private final AiRuntimePolicyService policy;
    private final PreviewAuthorizationService authorizations;
    private final ShotPromptContextService prompts;
    private final ShotQualityGateService quality;

    private final com.architecturalthinking.mediaos.control.ControlAutonomousService engineering;
    private final Ep0072Shot04DirectorRenderService originalRenderer;

    public PackageShotSceneController(PackageShotSceneService scenes,ShotRevisionAiClient ai,AiRuntimePolicyService policy,
            PreviewAuthorizationService authorizations,ShotPromptContextService prompts,ShotQualityGateService quality,
            com.architecturalthinking.mediaos.control.ControlAutonomousService engineering,Ep0072Shot04DirectorRenderService originalRenderer) {
        this.scenes=scenes;this.ai=ai;this.policy=policy;this.authorizations=authorizations;this.prompts=prompts;this.quality=quality;
        this.engineering=engineering;this.originalRenderer=originalRenderer;
    }

    private static boolean originalRenderPath(Shot shot){
        return "EP0072".equals(shot.episodeKey())&&"SHOT04".equals(shot.shotKey())
                &&Ep0072Shot04Timing.SOURCE_SHA.equals(shot.sourceHash());
    }
    @GetMapping("/coding-revisions")
    public Ep0072Shot04DirectorRenderService.SceneState codingRevisions(@PathVariable UUID packageId,@PathVariable String shotKey){
        var shot=scenes.shot(packageId,shotKey);
        var current=engineering.sceneRevisions(shot.id());
        if(!originalRenderPath(shot)||!Ep0072Shot04Timing.PACKAGE.equals(packageId.toString()))return current;
        var legacy=originalRenderer.scene(packageId);
        var all=new ArrayList<>(current.revisions());all.addAll(legacy.revisions());
        return new Ep0072Shot04DirectorRenderService.SceneState(current.enabled(),List.copyOf(all),current.universal(),current.universalCreationAvailable(),current.approvedSceneAssets());
    }
    record Fork(UUID parentRevisionId,Boolean initializeUniversal){Fork(UUID parentRevisionId){this(parentRevisionId,false);}}
    record Forked(UUID id,boolean legacyRender){}
    @PostMapping("/coding-revisions")
    @org.springframework.transaction.annotation.Transactional
    public Forked codingFork(@PathVariable UUID packageId,@PathVariable String shotKey,@RequestBody Fork request,HttpServletRequest http){
        UUID auditId=audit(http);
        var shot=scenes.shot(packageId,shotKey);
        boolean packageV8=originalRenderPath(shot)&&Ep0072Shot04Timing.PACKAGE.equals(packageId.toString());
        if(Boolean.TRUE.equals(request.initializeUniversal())){
            if(request.parentRevisionId()!=null)throw conflict("First-pass creation cannot select a source parent.");
            if(packageV8){
                if(!engineering.packageUniversalCreationAvailable(shot.id()))
                    throw conflict("Verified package graph creation unavailable.");
                var inputs=originalRenderer.packageUniversalInputs(packageId);
                return new Forked(engineering.initializePackageScene(shot.id(),auditId,inputs.inputs(),inputs.timeline()),false);
            }
            if(!engineering.packageFirstPassCreationAvailable(shot.id()))
                throw conflict("Verified first-pass package graph creation unavailable.");
            return new Forked(engineering.initializeFirstPassPackageScene(shot.id(),auditId),false);
        }
        var state=engineering.sceneRevisions(shot.id());
        if(state.universal()!=null){
            if(request.parentRevisionId()!=null||!state.universal().editable())throw conflict("Current package graph is not editable.");
            return new Forked(engineering.forkScene(shot.id(),null,auditId),false);
        }
        if(packageV8||engineering.packageFirstPassCreationAvailable(shot.id()))throw conflict("Verified package graph initialization required. Legacy source coding is disabled.");
        boolean legacy=false;
        UUID id=legacy?originalRenderer.fork(packageId,auditId,"/scene-chat/coding-revisions")
                :engineering.forkScene(shot.id(),request.parentRevisionId(),auditId);
        return new Forked(id,legacy);
    }

    public record Prompt(@Min(0) int expectedRevision,@NotBlank @Size(max=6000) String message) {}
    public record Render(@Min(1) int revision,@Min(600) @Max(9000) int maximumFrames,@NotBlank String decision) {}
    public record Lock(@Min(1) int revision,@NotNull UUID renderId,@NotBlank @Pattern(regexp="[a-f0-9]{64}") String artifactSha256,
                       @NotBlank String decision) {}

    @GetMapping
    public Map<String,Object> state(@PathVariable UUID packageId,@PathVariable String shotKey) {
        var shot=scenes.shot(packageId,shotKey);
        var revisions=scenes.revisions(shot);
        var state=new LinkedHashMap<String,Object>();
        state.put("shotKey",shotKey);state.put("title",shot.title());state.put("eligible",eligible(shot));
        state.put("locked",scenes.locked(packageId,shot));state.put("revisions",revisions);state.put("runs",scenes.runs(shot));
        state.put("aiReady",ai.usesDeepSeek(true)&&ai.configured(true)&&policy.shotRevisionPaidAiEnabled());
        state.put("renderEnabled",scenes.renderEnabled());
        if(eligible(shot)) {
            try {
                var input=scenes.inputs(packageId,shot,true);
                state.put("voiceTakeId",input.take().takeId());
                state.put("voiceRevision",input.take().revision());
                if(!revisions.isEmpty())state.put("maximumFrames",scenes.frames(input,revisions.getLast()));
            } catch(ResponseStatusException error){state.put("blocker",error.getReason());}
        } else if("EP0072".equals(shot.episodeKey())&&"SHOT04".equals(shot.shotKey())) {
            state.put("blocker","DeepSeek source corrections are not enabled for EP0072 SHOT04. Render SHOT04 uses the approved source already bundled on the Worker.");
        } else state.put("blocker","Historical SHOT is protected or has no verified concept/predecessor admission. For new EP009+ packages use the Director production workspace.");
        return state;
    }

    record Prepared(PackageShotSceneService.Inputs input,ShotPromptContextService.PreparedPrompt rules,
                    List<ShotQualityGateService.Assertion> checks,String payload,Map<String,Object> context) {}

    private Prepared prepare(UUID packageId,String key,Prompt request) {
        if(!ai.usesDeepSeek(true)||!ai.configured(true)||!policy.shotRevisionPaidAiEnabled())
            throw conflict("DeepSeek SHOT AI is not enabled. No fallback provider.");
        var shot=scenes.shot(packageId,key);
        var input=scenes.inputs(packageId,shot,false);
        if(scenes.activeRender(packageId,shot))throw conflict("Wait for the active render before revising this SHOT.");
        var revisions=scenes.revisions(shot);
        int current=revisions.isEmpty()?0:revisions.getLast().revision();
        if(current!=request.expectedRevision())throw conflict("SHOT revision changed.");
        var rules=prompts.prepare(packageId,key,request.message(),input.take().narration());
        var checks=quality.scopedAssertions(packageId);
        var context=new LinkedHashMap<String,Object>();
        context.put("packageId",packageId);context.put("episodeKey",shot.episodeKey());context.put("shotKey",key);
        context.put("title",shot.title());context.put("currentNarration",input.take().narration());
        context.put("currentVoiceDirection",input.voiceDirection());context.put("approvedVisualStory",input.take().storyJson());
        context.put("previousRenderId",input.predecessor().id());context.put("previousVideoSha256",input.predecessor().sha());
        context.put("currentVisualDirection",revisions.isEmpty()?"":revisions.getLast().visualDirection());
        context.put("recentConversation",revisions.stream().skip(Math.max(0,revisions.size()-4)).map(r->Map.of(
                "user",r.message(),"assistant",r.reply())).toList());
        context.put("deterministicChecks",checks);
        String payload=packageId+"|"+key+"|"+current+"|"+input.fingerprint()+"|"+rules.fingerprint()+"|"
                +digest(checks.toString())+"|"+digest(FactoryShotSceneCompiler.FORMAT_INSTRUCTIONS)+ai.binding()+"|"+request.message().trim();
        return new Prepared(input,rules,checks,payload,context);
    }

    @PostMapping("/preview")
    public Map<String,Object> preview(@PathVariable UUID packageId,@PathVariable String shotKey,@Valid @RequestBody Prompt request,HttpServletRequest http) {
        audit(http);
        var prepared=prepare(packageId,shotKey,request);
        var token=authorizations.issue(OPERATION,prepared.payload());
        return Map.of("authorizationToken",token.token(),"expiresAt",token.expiresAt(),"model",ai.model(true),
                "maxChargeMicros",ai.maximum(),"revision",request.expectedRevision());
    }

    @PostMapping("/run")
    public Map<String,Object> run(@PathVariable UUID packageId,@PathVariable String shotKey,@Valid @RequestBody Prompt request,HttpServletRequest http) {
        UUID auditId=audit(http);
        var prepared=prepare(packageId,shotKey,request);
        if(!String.valueOf(ai.maximum()).equals(http.getHeader("X-MediaOS-AI-Max-Charge-Micros")))
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,"Confirm the exact previewed charge.");
        String token=http.getHeader(AiSpendGuardAspect.PREVIEW_AUTHORIZATION_HEADER);
        authorizations.consume(token,OPERATION,prepared.payload());
        UUID call=policy.beginCall("SHOT_REVISION",OPERATION,ai.model(true),5500);
        AiUsageCapture.clear();
        ShotRevisionAiClient.Suggestion suggestion;
        try {
            suggestion=ai.revise(request.message(),prepared.context(),prepared.rules().appendix()+"\n\n"
                    +"VISUAL-ONLY PACKAGE REVISION: preserve currentNarration and currentVoiceDirection byte-for-byte, "
                    +"preserve approved concept 03: horizontal two-lane layout, navy gradient, phone left bank right, "
                    +"cyan encrypted data path above and distinct identity proof below. Unverified peer is hypothetical; "
                    +"signing key stays in bank; signature, certificate trust and hostname checks are distinct. "
                    +"Use existing premium model IDs, an exact opening spoken anchor within the first 32 frames, "
                    +"and preserve the SHOT05 seam. Never edit voice, locks or other SHOTs.\n"
                    +FactoryShotSceneCompiler.FORMAT_INSTRUCTIONS,true,packageId,UUID.fromString(token.trim()),call);
            recordUsage(call);
            policy.completeSuccess(call);
        } catch(Exception error){
            recordUsage(call);
            policy.completeFailure(call,"PACKAGE_SHOT_PROVIDER_FAILURE");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"DeepSeek failed. No revision saved; no automatic retry.");
        } finally {AiUsageCapture.clear();}
        if(!ShotQualityGateService.evaluate(prepared.checks(),Map.of("NARRATION",suggestion.narration(),
                "VOICE_DIRECTION",suggestion.voiceDirection(),"VISUAL_DIRECTION",suggestion.visualDirection())).passed())
            throw conflict("Production Memory deterministic quality gate failed.");
        scenes.save(packageId,shotKey,request.expectedRevision(),prepared.input().fingerprint(),request.message().trim(),suggestion,auditId);
        return state(packageId,shotKey);
    }

    @PostMapping("/render")
    public Map<String,Object> render(@PathVariable UUID packageId,@PathVariable String shotKey,@Valid @RequestBody Render request,HttpServletRequest http) {
        return Map.of("renderId",scenes.queue(packageId,shotKey,request.revision(),request.maximumFrames(),request.decision(),audit(http)));
    }

    @PostMapping("/lock")
    public Map<String,Object> lock(@PathVariable UUID packageId,@PathVariable String shotKey,@Valid @RequestBody Lock request,HttpServletRequest http) {
        audit(http);
        scenes.lock(packageId,shotKey,request.revision(),request.renderId(),request.artifactSha256(),request.decision());
        return state(packageId,shotKey);
    }

    private void recordUsage(UUID call) {
        var usage=AiUsageCapture.take();
        if(usage!=null)policy.recordUsage(call,usage.inputTokens(),usage.outputTokens(),usage.totalTokens(),usage.cachedInputTokens(),usage.reasoningTokens());
    }
    private static UUID audit(HttpServletRequest http) {
        DirectorIdentity.requireDirector();
        if(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> audit && audit.get("auditId") instanceof UUID id)return id;
        throw conflict("Audited Director preflight required.");
    }
}
