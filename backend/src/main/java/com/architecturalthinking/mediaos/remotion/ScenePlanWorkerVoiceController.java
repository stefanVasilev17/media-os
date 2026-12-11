package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import com.architecturalthinking.mediaos.workflow.ScenePlanVoiceAccess;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

@RestController
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="mediaos.scene-plan.execution-enabled",havingValue="true")
@RequestMapping("/api/v1/remotion/renders/worker")
public final class ScenePlanWorkerVoiceController {
    private final JdbcClient jdbc;private final MediaObjectStore objects;private final String secret;
    @Value("${RAILWAY_GIT_COMMIT_SHA:}") private String releaseCommit;
    @Value("${mediaos.scene-plan.native-verified-commit:}") private String verifiedCommit;
    @Value("${mediaos.scene-plan.continuity-verified-commit:}") private String continuityVerifiedCommit;
    public ScenePlanWorkerVoiceController(JdbcClient jdbc,MediaObjectStore objects,@Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String secret){this.jdbc=jdbc;this.objects=objects;this.secret=secret==null?"":secret.trim();}
    @GetMapping("/{renderId}/scene-plan-selected-voice")
    public ResponseEntity<byte[]> voice(@PathVariable UUID renderId,
            @RequestHeader(value="X-Media-OS-Worker-Key",required=false) String key,
            @RequestHeader(value="X-Media-OS-Worker",required=false) String worker,
            @RequestHeader(value="X-Media-OS-Worker-Source-Sha",required=false) String commit){
        if(secret.isBlank()||key==null||worker==null||worker.isBlank()||worker.length()>160||commit==null||!commit.matches("[a-f0-9]{40}")||!commit.equals(releaseCommit)||!commit.equals(verifiedCommit)
                ||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),key.trim().getBytes(StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Worker credentials and exact build SHA required.");
        var a=ScenePlanVoiceAccess.forClaimedRender(jdbc,renderId,worker.trim(),commit,continuityVerifiedCommit);
        byte[] bytes=objects.downloadVerified(a.objectKey(),a.sha256(),a.bytes());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType(a.contentType())).body(bytes);
    }
}
