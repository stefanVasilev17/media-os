package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.system.AiSpendGuardAspect;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/research")
public class EpisodeResearchAgentController {
    private final EpisodeResearchAgentService agent;
    private final EpisodeWorkspaceService workspace;

    public EpisodeResearchAgentController(EpisodeResearchAgentService agent, EpisodeWorkspaceService workspace) {
        this.agent = agent;
        this.workspace = workspace;
    }

    public record Request(@NotNull @Min(0) Integer expectedRevision) {}
    public record SourcesRequest(@NotNull @Min(1) Integer expectedRevision,
                                 @NotNull String sources) {}

    @PostMapping("/preview")
    public Map<String,Object> preview(@PathVariable UUID episodeId,
                                      @Valid @RequestBody Request request) {
        workspace.requireRevisionDirectorIfApplicable(episodeId);
        return agent.preview(episodeId, request.expectedRevision());
    }

    @PutMapping("/sources")
    public Map<String,Object> sources(@PathVariable UUID episodeId,
                                      @Valid @RequestBody SourcesRequest req,
                                      HttpServletRequest http) {
        workspace.requireRevisionDirectorIfApplicable(episodeId);
        Object preflight = http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if (!(preflight instanceof Map<?,?> audit) || !(audit.get("auditId") instanceof UUID auditId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited Director action required.");
        return agent.attachSources(episodeId, req.expectedRevision(),req.sources(),auditId);
    }

    @PostMapping(value="/run",headers="!X-MediaOS-Stream")
    public Map<String,Object> generate(@PathVariable UUID episodeId,
                                       @Valid @RequestBody Request request,
                                       HttpServletRequest http) {
        workspace.requireRevisionDirectorIfApplicable(episodeId);
        Object preflight = http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT");
        if (!(preflight instanceof Map<?,?> audit) || !(audit.get("auditId") instanceof UUID auditId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Audited episode preflight required.");
        return agent.generate(episodeId, request.expectedRevision(),
                http.getHeader(AiSpendGuardAspect.PREVIEW_AUTHORIZATION_HEADER), auditId);
    }
    @PostMapping(value="/run",headers="X-MediaOS-Stream=progress",produces="text/event-stream")
    public void generateStreaming(@PathVariable UUID episodeId,
                                  @Valid @RequestBody Request request,
                                  HttpServletRequest http,
                                  jakarta.servlet.http.HttpServletResponse response) throws Exception {
        com.architecturalthinking.mediaos.system.DirectorIdentity.requireDirector();
        // Same endpoint, same security/preflight and single-use preview checks. No async context transfer.
        if (!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> audit)
                || !(audit.get("auditId") instanceof UUID))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited episode preflight required.");
        response.setContentType("text/event-stream");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control","no-store");
        response.setHeader("X-Accel-Buffering","no");
        var writer=response.getWriter();
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
        java.util.function.BiConsumer<String,Object> send=(kind,data)->{
            try {
                writer.write("event: "+kind+"\ndata: "+mapper.writeValueAsString(data)+"\n\n");
                writer.flush();
                if(writer.checkError()) throw new IllegalStateException("PROGRESS_CLIENT_DISCONNECTED");
            } catch(com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IllegalStateException("PROGRESS_ENCODING_FAILED",e);
            }
        };
        var last=new java.util.concurrent.atomic.AtomicReference<String>();
        try(var scope=com.architecturalthinking.mediaos.ai.GatewayProgress.open(status->{
            if(!status.equals(last.getAndSet(status))) send.accept("progress",Map.of("status",status));
        })) {
            var result=generate(episodeId,request,http);
            send.accept("result",result);
        } catch(Exception failure) {
            // No retries, no raw provider errors; a committed draft is discoverable by refresh.
            if(!response.isCommitted()) throw failure;
            send.accept("error",Map.of("message","Research did not return a confirmed result. Refresh before deciding on another paid call."));
        }
    }
}
