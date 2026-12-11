package com.architecturalthinking.mediaos.workflow;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episode-packages/{packageId}/shots")
public final class ScenePlanExecutionController {
    private final ScenePlanExecutionService service;
    public ScenePlanExecutionController(ScenePlanExecutionService service){this.service=service;}
    @GetMapping("/{shotKey}/scene-plan/next-preview")
    public ScenePlanProductionProofVerifier.NextPreview nextPreview(@PathVariable UUID packageId,@PathVariable String shotKey){
        return service.nextPreview(packageId,shotKey);
    }
    @PostMapping(value="/SHOT01/scene-plan/render",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ScenePlanExecutionService.Receipt queue(@PathVariable UUID packageId,
            @RequestPart("request") ScenePlanExecutionContract.Request request,
            @RequestPart("prototypes") List<MultipartFile> prototypes,@RequestPart(value="revision",required=false) ScenePlanExecutionService.RevisionSelection revision,HttpServletRequest http){
        if(!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> audit)
                ||!(audit.get("auditId") instanceof UUID id))throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director creation approval required.");
        return revision==null?service.queue(packageId,request,prototypes,id):service.queueRevision(packageId,request,prototypes,id,revision);
    }
    @PostMapping(value="/{shotKey}/scene-plan/render",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ScenePlanExecutionService.Receipt queueLater(@PathVariable UUID packageId,@PathVariable String shotKey,
            @RequestPart("request") ScenePlanExecutionContract.Request request,
            @RequestPart("prototypes") List<MultipartFile> prototypes,@RequestPart(value="revision",required=false) ScenePlanExecutionService.RevisionSelection revision,HttpServletRequest http){
        return service.queueContinued(packageId,shotKey,request,prototypes,ScenePlanDirectorReviewController.audit(http),revision);
    }
    @PostMapping("/{shotKey}/scene-plan/revision-preview")
    public ScenePlanExecutionService.RevisionPreview previewRevisionLater(@PathVariable UUID packageId,@PathVariable String shotKey,
            @RequestBody ScenePlanExecutionService.RevisionSelection selection,HttpServletRequest http){
        ScenePlanDirectorReviewController.audit(http);
        return service.previewRevision(packageId,shotKey,selection);
    }
    @PostMapping("/SHOT01/scene-plan/revision-preview")
    public ScenePlanExecutionService.RevisionPreview previewRevision(@PathVariable UUID packageId,@RequestBody ScenePlanExecutionService.RevisionSelection selection,HttpServletRequest http){
        ScenePlanDirectorReviewController.audit(http);
        return service.previewRevision(packageId,selection);
    }
}
