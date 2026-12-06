package com.architecturalthinking.mediaos.orchestration;

import com.architecturalthinking.mediaos.concept.*;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/v1/concept-batches/{id}/feedback-revision/{packet}/link")
@ConditionalOnProperty(name={"mediaos.agent-dispatch.enabled","mediaos.agent-result.enabled","mediaos.worker-auth.enabled",
    "mediaos.concept-studio.enabled","mediaos.concept-director-feedback.enabled","mediaos.concept-feedback-revision.enabled"},havingValue="true")
public class FeedbackRevisionLinkController {
    private final FeedbackRevisionService feedback;
    private final AgentCorrectionHistoryReader reader;
    FeedbackRevisionLinkController(FeedbackRevisionService feedback,AgentDispatchService agents){
        this.feedback=feedback;this.reader=new AgentCorrectionHistoryReader(agents);
    }
    public record LinkInput(UUID targetAgentRun,String expectedPacketSha256,boolean confirmLink){}
    @PostMapping public ResponseEntity<FeedbackRevisionService.Packet> link(@PathVariable UUID id,@PathVariable UUID packet,
            @RequestBody LinkInput input,HttpServletRequest request){
        DirectorIdentity.requireDirector();
        if(input==null||input.targetAgentRun()==null||input.expectedPacketSha256()==null||!input.expectedPacketSha256().matches("[0-9a-f]{64}")||!input.confirmLink())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Exact target run and explicit Director link required.");
        if(!(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m)||!Boolean.TRUE.equals(m.get("passed"))||!(m.get("auditId") instanceof UUID audit))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        var p=feedback.read(id,packet);
        if(!p.sha256().equals(input.expectedPacketSha256())||input.targetAgentRun().equals(p.sourceAgentRun()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Packet or target identity conflict.");
        try{
            var chain=reader.readChain(input.targetAgentRun());
            var qa=ConceptCorrectionHistory.project(chain.evidence());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(feedback.link(id,packet,input.expectedPacketSha256(),
                input.targetAgentRun(),audit,qa,chain.baseline(),chain.revised()));
        }catch(AgentTaskLedger.Conflict|IllegalArgumentException e){
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Current verified target QA chain required.");
        }catch(IOException e){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Target QA evidence unavailable.");
        }
    }
}
