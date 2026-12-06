package com.architecturalthinking.mediaos.concept;

import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.UUID;

/** Offline preview only. Neither endpoint admits tasks, records verified delivery nor modifies approval. */
@RestController
@RequestMapping("/api/v1/concept-batches/{id}/feedback-revision/{packet}/offline-v2")
@ConditionalOnProperty(name={"mediaos.concept-studio.enabled","mediaos.concept-director-feedback.enabled",
    "mediaos.concept-feedback-revision.enabled","mediaos.concept-feedback-aware-v2.enabled"},havingValue="true")
public class FeedbackAwareController {
    private final FeedbackRevisionService packets;
    private final FeedbackAwareJson contract=new FeedbackAwareJson();
    public FeedbackAwareController(FeedbackRevisionService packets){this.packets=packets;}
    public record Submission(UUID targetRun,UUID revisionRequest,UUID qaRequest,String revisionJson,String qaJson){}
    @GetMapping
    public ResponseEntity<FeedbackAwareJson.Handoff> input(@PathVariable UUID id,@PathVariable UUID packet,
            @RequestParam UUID targetRun,@RequestParam UUID revisionRequest,@RequestParam UUID qaRequest){
        DirectorIdentity.requireDirector();
        try{return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(contract.input(packets.read(id,packet),targetRun,revisionRequest,qaRequest));}
        catch(IllegalArgumentException e){throw invalid();}
    }
    @PostMapping("/validate")
    public ResponseEntity<?> validate(@PathVariable UUID id,@PathVariable UUID packet,@RequestBody Submission input,HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof java.util.Map<?,?> m)||!Boolean.TRUE.equals(m.get("passed"))||!(m.get("auditId") instanceof UUID))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        if(input==null)throw invalid();
        try{
            var expected=contract.input(packets.read(id,packet),input.targetRun(),input.revisionRequest(),input.qaRequest());
            Object result=input.qaJson()==null?contract.revisionCheck(expected,input.revisionJson()):contract.validate(expected,input.revisionJson(),input.qaJson());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
        }catch(IOException|IllegalArgumentException e){throw invalid();}
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Offline feedback contract invalid.");}
}
