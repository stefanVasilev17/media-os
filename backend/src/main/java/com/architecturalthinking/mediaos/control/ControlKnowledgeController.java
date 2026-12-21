package com.architecturalthinking.mediaos.control;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
public class ControlKnowledgeController {
    private final ControlKnowledgeService service;
    public ControlKnowledgeController(ControlKnowledgeService service){this.service=service;}
    record Body(String note,String token){}
    @PostMapping("/api/v1/episodes/{episodeId}/control/tasks/{task}/knowledge/preview") public Object preview(@PathVariable UUID episodeId,@PathVariable UUID task,@RequestBody Body body,HttpServletRequest request){return service.preview(episodeId,task,body.note(),audit(request));}
    @PostMapping("/api/v1/episodes/{episodeId}/control/tasks/{task}/knowledge/promote") public Object promote(@PathVariable UUID episodeId,@PathVariable UUID task,@RequestBody Body body,HttpServletRequest request){return service.promote(episodeId,task,body.note(),body.token(),audit(request));}
    @PostMapping("/api/v1/control/development/tasks/{task}/knowledge/preview") public Object devPreview(@PathVariable UUID task,@RequestBody Body body,HttpServletRequest request){return service.preview(null,task,body.note(),audit(request));}
    @PostMapping("/api/v1/control/development/tasks/{task}/knowledge/promote") public Object devPromote(@PathVariable UUID task,@RequestBody Body body,HttpServletRequest request){return service.promote(null,task,body.note(),body.token(),audit(request));}
    private UUID audit(HttpServletRequest request){DirectorIdentity.requireDirector();if(request.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> m&&m.get("auditId") instanceof UUID id)return id;throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited preflight required.");}
}
