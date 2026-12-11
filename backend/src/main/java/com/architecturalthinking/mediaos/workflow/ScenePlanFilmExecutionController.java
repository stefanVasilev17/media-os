package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import java.util.UUID;
import java.util.function.Supplier;

/** No new legacy endpoint or publishing authorization. Private, owner-scoped master only. */
@RestController
@ConditionalOnProperty(name="mediaos.scene-plan.assembly-enabled",havingValue="true")
@RequestMapping("/api/v1/episode-packages/{packageId}/scene-plan")
class ScenePlanFilmExecutionController {
    private final ScenePlanFilmExecutionService service;
    private final MediaObjectStore store;
    ScenePlanFilmExecutionController(ScenePlanFilmExecutionService service,MediaObjectStore store){this.service=service;this.store=store;}
    @PostMapping("/assemble") @ResponseStatus(HttpStatus.ACCEPTED)
    ScenePlanFilmExecutionService.Status assemble(@PathVariable UUID packageId,@RequestBody ScenePlanFilmExecutionService.Request input,HttpServletRequest request){
        return guarded(()->service.queue(packageId,input,ScenePlanDirectorReviewController.audit(request),request));
    }
    @GetMapping("/master")
    ScenePlanFilmExecutionService.Status status(@PathVariable UUID packageId){return guarded(()->service.status(packageId));}
    @GetMapping("/master/video")
    ResponseEntity<StreamingResponseBody> video(@PathVariable UUID packageId,@RequestParam("v") UUID version,
            @RequestHeader(value=HttpHeaders.RANGE,required=false) String range,@RequestParam(defaultValue="false") boolean download){
        return stream(guarded(()->service.authorizedArtifact(packageId,version,false)),range,download);
    }
    /** Canonical is a private download; browser playback remains the separate MP4. */
    @GetMapping("/master/canonical")
    ResponseEntity<StreamingResponseBody> canonical(@PathVariable UUID packageId,@RequestParam("v") UUID version,
            @RequestHeader(value=HttpHeaders.RANGE,required=false) String range){
        return stream(guarded(()->service.authorizedArtifact(packageId,version,true)),range,true);
    }
    private ResponseEntity<StreamingResponseBody> stream(OptionBPublication.Blob m,String range,boolean download){
        var r=EpisodeReelController.range(range,m.bytes());
        HttpHeaders h=new HttpHeaders();h.setContentType(MediaType.valueOf(m.kind().contentType));h.setCacheControl("private, no-store");
        h.set(HttpHeaders.ACCEPT_RANGES,"bytes");h.setContentLength(r.last()-r.first()+1);
        if(download)h.set(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"master-"+m.id()+(m.kind()==OptionBPublication.Kind.CANONICAL?".mov":".mp4")+"\"");
        if(range!=null)h.set(HttpHeaders.CONTENT_RANGE,"bytes "+r.first()+"-"+r.last()+"/"+m.bytes());
        StreamingResponseBody body=out->store.optionBStorage().streamRange(m,r.first(),r.last(),out);
        return new ResponseEntity<>(body,h,range==null?HttpStatus.OK:HttpStatus.PARTIAL_CONTENT);
    }
    private <T> T guarded(Supplier<T> operation){
        DirectorIdentity.requireDirector();
        try{return operation.get();}
        catch(IllegalArgumentException|IllegalStateException failure){
            String reason=failure.getMessage();throw new ResponseStatusException(HttpStatus.CONFLICT,
                    reason!=null&&reason.matches("[A-Z0-9_]{3,100}")?reason:"GENERIC_ASSEMBLY_BLOCKED");
        }
    }
}
