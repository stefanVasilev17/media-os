package com.architecturalthinking.mediaos.control;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/control/development/runs")
public class ControlAutonomousController {
    private final ControlAutonomousService service;
    private final ReviewedSceneReleaseService sceneReleases;
    private final com.architecturalthinking.mediaos.workflow.ReviewedSceneRenderService sceneRenders;
    public ControlAutonomousController(ControlAutonomousService service,ReviewedSceneReleaseService sceneReleases,com.architecturalthinking.mediaos.workflow.ReviewedSceneRenderService sceneRenders){this.service=service;this.sceneReleases=sceneReleases;this.sceneRenders=sceneRenders;}
    record Start(ControlAutonomousService.Input task,String token){}
    record DeploymentApproval(String commitSha){}
    @GetMapping public Object list(){return service.view();}
    @GetMapping("/{run}") public Object get(@PathVariable UUID run){return service.get(run);}
    @GetMapping("/{run}/recovery") public ResponseEntity<Object> recovery(@PathVariable UUID run){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.recover(run));}
    @GetMapping("/{run}/recovery/status") public ResponseEntity<Object> recoveryStatus(@PathVariable UUID run){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.recoveryStatus(run));
    }
    record RecoveryStart(ControlAutonomousService.RecoveryReviewInput task,String token){}
    @PostMapping("/{run}/recovery/preview") public Object recoveryPreview(@PathVariable UUID run,@RequestBody ControlAutonomousService.RecoveryReviewInput task,HttpServletRequest request){
        return service.previewRecovery(run,task,audit(request));
    }
    @PostMapping("/{run}/recovery/start") public Object recoveryStart(@PathVariable UUID run,@RequestBody RecoveryStart body,HttpServletRequest request){
        return service.startRecovery(run,body.task(),body.token(),audit(request));
    }
    @GetMapping("/{run}/feedback") public Object feedback(@PathVariable UUID run){return service.feedback(run);}
    @PostMapping("/preview") public Object preview(@RequestBody ControlAutonomousService.Input task,HttpServletRequest request){return service.preview(task,audit(request));}
    @PostMapping("/start") public Object start(@RequestBody Start body,HttpServletRequest request){return service.start(body.task(),body.token(),audit(request));}
    @PostMapping("/{run}/cancel") public Object cancel(@PathVariable UUID run,HttpServletRequest request){return service.cancel(run,audit(request));}
    @PostMapping("/{run}/deploy") public Object deploy(@PathVariable UUID run,@RequestBody DeploymentApproval body,HttpServletRequest request){
        return service.approveDeployment(run,body.commitSha(),audit(request));
    }
    record ReviewedApproval(String commitSha,boolean confirmReviewedBuild,boolean confirmDynamicScene){
        ReviewedApproval(String commitSha,boolean confirmReviewedBuild){this(commitSha,confirmReviewedBuild,false);}
    }
    record SceneRenderApproval(UUID revisionId,String commitSha,boolean confirmCpuRender,boolean confirmVisualLock,UUID lockRenderId,String artifactSha256,Integer maximumFrames){
        SceneRenderApproval(UUID revisionId,String commitSha,boolean confirmCpuRender,boolean confirmVisualLock,UUID lockRenderId,String artifactSha256){this(revisionId,commitSha,confirmCpuRender,confirmVisualLock,lockRenderId,artifactSha256,null);}
        SceneRenderApproval(UUID revisionId,String commitSha,boolean confirmCpuRender){this(revisionId,commitSha,confirmCpuRender,false,null,null);}
    }
    @GetMapping("/{run}/scene-release") public Object sceneRelease(@PathVariable UUID run,
            @RequestParam(required=false) String preflightCommit,@RequestParam(defaultValue="false") boolean blockers){
        if(blockers)return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sceneReleases.productionBlockers(run));
        return preflightCommit==null?sceneReleases.status(run):
            ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(sceneReleases.preflight(run,preflightCommit));
    }
    @PostMapping("/{run}/scene-release") public Object sceneRelease(@PathVariable UUID run,@RequestBody ReviewedApproval body,HttpServletRequest request){
        if(body.confirmDynamicScene()&&body.confirmReviewedBuild())throw new ResponseStatusException(HttpStatus.CONFLICT,"Choose exactly one release mode.");
        return body.confirmDynamicScene()?sceneReleases.approveDynamic(run,body.commitSha(),audit(request),true):
            sceneReleases.approve(run,body.commitSha(),audit(request),body.confirmReviewedBuild());
    }
    @GetMapping("/{run}/scene-render") public Object sceneRender(@PathVariable UUID run){return sceneRenders.status(run);}
    @PostMapping("/{run}/scene-render") public Object sceneRender(@PathVariable UUID run,@RequestBody SceneRenderApproval body,HttpServletRequest request){
        if(body.confirmVisualLock()&&body.confirmCpuRender())throw new ResponseStatusException(HttpStatus.CONFLICT,"Choose exactly one visual operation.");
        if(body.confirmVisualLock())return sceneRenders.lock(run,body.revisionId(),body.lockRenderId(),body.commitSha(),body.artifactSha256(),true,audit(request));
        return sceneRenders.queue(run,body.revisionId(),body.commitSha(),body.confirmCpuRender(),audit(request),body.maximumFrames());
    }
    private UUID audit(HttpServletRequest request){
        if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;
        throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited engineering preflight required.");
    }
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> failure(ResponseStatusException e){
        if(e instanceof ReviewedSceneReleaseService.AdmissionRejected release)
            return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(Map.of("message","Reviewed scene release admission rejected.","code",release.code()));
        if(e instanceof RecoveryReviewAdmission.Rejected recovery)
            return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(Map.of("message","Recovery review admission rejected.","code",recovery.code()));
        if(e.getReason()!=null&&e.getReason().matches("RECOVERY_UNIVERSAL_[A-Z_]+"))
            return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(Map.of("message","Saved universal scene review could not be prepared.","code",e.getReason()));
        if(e.getReason()!=null&&e.getReason().matches("SCENE_PREVIEW_(AUDIT|LIMITS|REVISION|PAID_POLICY|SOURCE|AUTHORIZATION)"))
            return ResponseEntity.status(e.getStatusCode()).cacheControl(CacheControl.noStore()).body(Map.of("message","Scene correction could not be prepared.","code",e.getReason()));
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message","Engineering request rejected; refresh task state."));
    }
}
