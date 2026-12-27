package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.control.ControlAutonomousService;
import com.architecturalthinking.mediaos.system.DirectorIdentity;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/episodes/{episodeId}/shots/{shotKey}/scene-chat/revisions")
public class NativeDirectorSceneChatController {
    private final EpisodeWorkspaceService episodes;
    private final EpisodeDirectorOverviewController director;
    private final ControlAutonomousService coding;
    @org.springframework.beans.factory.annotation.Autowired private EpisodeRevisionVideoController revisionVideo;

    public NativeDirectorSceneChatController(EpisodeWorkspaceService episodes, EpisodeDirectorOverviewController director,
                                             ControlAutonomousService coding) {
        this.episodes=episodes;
        this.director=director;
        this.coding=coding;
    }

    private Map<String,Object> requireShot(UUID episode, String shot) {
        DirectorIdentity.requireDirector();
        var overview=director.directorOverview(episode);
        if (!(overview.get("shots") instanceof List<?> shots)
                || shots.stream().noneMatch(row -> row instanceof Map<?,?> item && shot.equals(item.get("shotKey")))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"SHOT not found in this native episode.");
        }
        return overview;
    }

    private boolean canFork(Map<String,Object> overview) {
        return episodes.writesEnabled() && overview.get("stages") instanceof List<?> stages
            && stages.stream().anyMatch(row -> row instanceof Map<?,?> stage && "SCRIPT".equals(stage.get("stageKey"))
                && "LOCKED".equals(stage.get("status")) && stage.get("revision") instanceof Number n && n.intValue()>0);
    }

    @GetMapping
    public Ep0072Shot04DirectorRenderService.SceneState history(@PathVariable UUID episodeId,@PathVariable String shotKey) {
        return coding.nativeSceneRevisions(episodeId,shotKey,canFork(requireShot(episodeId,shotKey)));
    }

    public record Fork(UUID parentRevisionId,Boolean initializeUniversal) {
        public Fork(UUID parentRevisionId){this(parentRevisionId,false);}
    }

    @PostMapping
    @org.springframework.transaction.annotation.Transactional
    public Map<String,UUID> fork(@PathVariable UUID episodeId,@PathVariable String shotKey,
                                 @RequestBody Fork request,HttpServletRequest http) {
        if (!canFork(requireShot(episodeId,shotKey)))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Episode writes and a Director-locked Script are required.");
        if (!(http.getAttribute("MEDIA_OS_CREATION_PREFLIGHT") instanceof Map<?,?> audit)
                || !(audit.get("auditId") instanceof UUID id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Audited Director preflight required.");
        if(Boolean.TRUE.equals(request.initializeUniversal())){
            if(request.parentRevisionId()!=null||revisionVideo==null||!coding.universalCreationAvailable(episodeId,shotKey))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"New universal scene creation unavailable.");
            // Reuse the exact existing approved voice/visual compiler, no AI or render call.
            var inputs=revisionVideo.universalInitialInputs(episodeId,shotKey,coding.sceneBaseCommit());
            return Map.of("id",coding.initializeNativeScene(episodeId,shotKey,id,inputs));
        }
        return Map.of("id",coding.forkNativeScene(episodeId,shotKey,request.parentRevisionId(),id));
    }
}
