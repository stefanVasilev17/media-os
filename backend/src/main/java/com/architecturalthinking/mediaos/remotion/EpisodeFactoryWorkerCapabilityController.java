package com.architecturalthinking.mediaos.remotion;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/remotion/renders/worker")
public class EpisodeFactoryWorkerCapabilityController {
    private final JdbcClient jdbc;
    private final ObjectMapper mapper;
    private final String secret;

    public EpisodeFactoryWorkerCapabilityController(JdbcClient jdbc,ObjectMapper mapper,
            @Value("${MEDIA_OS_RENDER_WORKER_KEY:}") String workerKey) {
        this.jdbc=jdbc;
        this.mapper=mapper;
        this.secret=workerKey==null?"":workerKey.trim();
    }

    public record Capability(String sourceCommit,List<String> sceneKeys,boolean buildChecked,boolean reviewedReleaseProtocol,String railwayDeploymentId,boolean reviewedBaseline,boolean dynamicRuntimeReady,String dynamicRuntimeReason,boolean universalSceneBuildChecked,boolean packageV8BuildChecked) {
        public Capability(String sourceCommit,List<String> sceneKeys,boolean buildChecked,boolean reviewedReleaseProtocol,String railwayDeploymentId,boolean reviewedBaseline,boolean dynamicRuntimeReady,String dynamicRuntimeReason,boolean universalSceneBuildChecked){this(sourceCommit,sceneKeys,buildChecked,reviewedReleaseProtocol,railwayDeploymentId,reviewedBaseline,dynamicRuntimeReady,dynamicRuntimeReason,universalSceneBuildChecked,false);}
        public Capability(String sourceCommit,List<String> sceneKeys,boolean buildChecked,boolean reviewedReleaseProtocol,String railwayDeploymentId,boolean reviewedBaseline,boolean dynamicRuntimeReady,String dynamicRuntimeReason){this(sourceCommit,sceneKeys,buildChecked,reviewedReleaseProtocol,railwayDeploymentId,reviewedBaseline,dynamicRuntimeReady,dynamicRuntimeReason,false);}
        public Capability(String sourceCommit,List<String> sceneKeys,boolean buildChecked,boolean reviewedReleaseProtocol,String railwayDeploymentId,boolean reviewedBaseline){this(sourceCommit,sceneKeys,buildChecked,reviewedReleaseProtocol,railwayDeploymentId,reviewedBaseline,false,null);}
        public Capability(String sourceCommit,List<String> sceneKeys,boolean buildChecked){this(sourceCommit,sceneKeys,buildChecked,false,null,false);}
    }

    static void validate(Capability data) {
        if(data==null||data.sourceCommit()==null
                ||!data.sourceCommit().matches("[a-f0-9]{40}")
                ||data.sceneKeys()==null||data.sceneKeys().size()>256
                ||new HashSet<>(data.sceneKeys()).size()!=data.sceneKeys().size()
                ||data.sceneKeys().stream().anyMatch(key->
                    key==null || !key.matches("EP[0-9]{3,}-SHOT[0-9]{2}")
                    ||key.startsWith("EP001-") || key.startsWith("EP002-"))
                ||!data.buildChecked()||(data.packageV8BuildChecked()&&(!data.universalSceneBuildChecked()||!data.reviewedReleaseProtocol()||!data.reviewedBaseline()||!data.sceneKeys().contains("EP0072-SHOT04")))||(data.dynamicRuntimeReady()&&(!data.reviewedReleaseProtocol()||!("DYNAMIC_RUNTIME_PROVEN".equals(data.dynamicRuntimeReason())||"DECLARATIVE_RUNTIME_PROVEN".equals(data.dynamicRuntimeReason()))))
                ||(data.dynamicRuntimeReason()!=null&&!java.util.Set.of("DISABLED","ISOLATION_PROBE_FAILED","DYNAMIC_MOUNT_PROBE_FAILED","DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN","DYNAMIC_COMPILER_NOT_PROVEN","DYNAMIC_RUNTIME_PROVEN","DECLARATIVE_RUNTIME_PROVEN").contains(data.dynamicRuntimeReason()))||(data.reviewedBaseline()&&!data.reviewedReleaseProtocol())||(data.reviewedReleaseProtocol()&&(data.railwayDeploymentId()==null||!data.railwayDeploymentId().matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Worker must provide source SHA, safe scene inventory and successful build attestation.");
    }

    @PostMapping("/factory-capability")
    public Map<String,Object> heartbeat(
            @RequestHeader(value="X-Media-OS-Worker-Key",required=false) String workerKey,
            @RequestHeader(value="X-Media-OS-Worker",required=false) String workerId,
            @RequestBody Capability body) {
        requireWorker(workerKey,workerId);
        validate(body);
        String json;
        try{json=mapper.writeValueAsString(body.sceneKeys());}
        catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Factory worker scene inventory cannot be serialized.");}
        jdbc.sql("""
                insert into episode_factory_worker_capability(
                    worker_id,source_commit,bundled_scenes,build_checked,last_heartbeat_at,reviewed_release_protocol,railway_deployment_id,reviewed_baseline,dynamic_runtime_ready,dynamic_runtime_reason,universal_scene_build_checked,package_v8_build_checked
                ) values(:worker,:sha,cast(:keys as jsonb),true,now(),:reviewed,:deployment,:baseline,:dynamic,:reason,:universal,:packageV8)
                on conflict (worker_id) do update
                  set source_commit=excluded.source_commit,
                      bundled_scenes=excluded.bundled_scenes,
                      build_checked=true,last_heartbeat_at=now(),reviewed_release_protocol=excluded.reviewed_release_protocol,railway_deployment_id=excluded.railway_deployment_id,reviewed_baseline=excluded.reviewed_baseline,
                      dynamic_runtime_ready=excluded.dynamic_runtime_ready,dynamic_runtime_reason=excluded.dynamic_runtime_reason,universal_scene_build_checked=excluded.universal_scene_build_checked,package_v8_build_checked=excluded.package_v8_build_checked
                """).param("worker",workerId.trim())
                .param("sha",body.sourceCommit()).param("keys",json).param("reviewed",body.reviewedReleaseProtocol()).param("deployment",body.railwayDeploymentId()).param("baseline",body.reviewedBaseline()).param("dynamic",body.dynamicRuntimeReady())
                .param("reason",body.dynamicRuntimeReason()==null?"NOT_REPORTED":body.dynamicRuntimeReason()).param("universal",body.universalSceneBuildChecked()).param("packageV8",body.packageV8BuildChecked()).update();
        return Map.of("state","FACTORY_BUNDLE_REPORTED",
                "sceneCount",body.sceneKeys().size(),
                "sourceCommit",body.sourceCommit());
    }

    private void requireWorker(String key,String worker) {
        if(secret.isBlank()||key==null||worker==null
                ||worker.isBlank()||worker.length()>160
                ||!MessageDigest.isEqual(secret.getBytes(StandardCharsets.UTF_8),
                        key.trim().getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Authenticated Remotion CPU worker credentials required.");
    }
}
