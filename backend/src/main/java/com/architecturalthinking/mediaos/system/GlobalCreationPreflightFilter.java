package com.architecturalthinking.mediaos.system;

import com.architecturalthinking.mediaos.workflow.ProductionMemoryService;
import com.architecturalthinking.mediaos.workflow.ProductionOverviewService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Unified entry preflight for all state-changing MediaOS API requests.
 * This is context verification, not a replacement for semantic QA or Director approval.
 * Autonomous background jobs separately run the same preflight at execution time.
 */
@Component
// Spring Security must authorize the request before this filter writes an audit record.
@Order(Ordered.LOWEST_PRECEDENCE - 100)
public class GlobalCreationPreflightFilter extends OncePerRequestFilter {

    private static final UUID RENDER_PROJECT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final java.util.regex.Pattern FINAL_REMOTION_CALLBACK = java.util.regex.Pattern.compile(
            "^/api/v1/remotion/(?:renders/worker|gpu-renders)/([0-9a-fA-F-]{36})/(complete|fail|start)$");
    private static final java.util.regex.Pattern LEGACY_SPLINE_GPU_CALLBACK = java.util.regex.Pattern.compile(
            "^/api/v1/spline/gpu-renders/([0-9a-fA-F-]{36})/(start|complete|fail)$");
    private final ProductionMemoryService memory;
    private final ObjectMapper mapper;
    private final JdbcClient jdbc;

    @Autowired
    public GlobalCreationPreflightFilter(ProductionMemoryService memory, ObjectMapper mapper,
                                         JdbcClient jdbc) {
        this.memory = memory;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    GlobalCreationPreflightFilter(ProductionMemoryService memory, ObjectMapper mapper) {
        this(memory, mapper, null);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = apiPath(request);
        if (!path.startsWith("/api/v1/")) return true;
        if (path.startsWith("/api/v1/auth/")) return true;
        // Telemetry and non-artifact worker progress must not grow the audit table
        // on every poll. The creation request and final render write remain guarded.
        if (path.equals("/api/v1/worker/verification/claim")
                || path.matches("^/api/v1/worker/verification/[0-9a-fA-F-]{36}/complete$")
                || path.equals("/api/v1/worker/runner/heartbeat")
                || path.equals("/api/v1/remotion/renders/worker/claim")
                || path.equals("/api/v1/remotion/renders/worker/factory-capability")
                || path.matches("^/api/v1/remotion/renders/worker/[^/]+/progress$")
                || path.matches("^/api/v1/worker/spline/jobs/[^/]+/started$")) return true;
        return switch (request.getMethod().toUpperCase(Locale.ROOT)) {
            case "POST", "PUT", "PATCH", "DELETE" -> false;
            default -> true;
        };
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = apiPath(request);
        // EP002 creative preview jobs have an immutable, Director-created SHOT lineage,
        // but do not yet have an episode row. Their authenticated worker completion is a
        // continuation of the original approved creation, not a new episode creation.
        // Do not invent EP001 episode identity or skip preflight for unlinked jobs.
        if (isVerifiedEp002WorkerContinuation(request)) {
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",
                    Map.of("continuation", "EP002_VERIFIED_SHOT_RENDER"));
            chain.doFilter(request, response);
            return;
        }
        if (isVerifiedEp002MasterWorkerContinuation(request)) {
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",
                    Map.of("continuation", "EP002_DIRECTOR_AUTHORIZED_FULL_MASTER"));
            chain.doFilter(request, response);
            return;
        }
        if(isVerifiedEp006WorkerContinuation(request)){
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("continuation","EP006_DIRECTOR_APPROVED_SOURCE_PINNED_SHOT_RENDER"));
            chain.doFilter(request,response);return;
        }
        if(isVerifiedEp0072WorkerContinuation(request)||isVerifiedEp0072Shot02WorkerContinuation(request)||isVerifiedEp0072Shot03WorkerContinuation(request)){
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("continuation","EP0072_DIRECTOR_APPROVED_SOURCE_PINNED_SHOT_RENDER"));
            chain.doFilter(request,response);return;
        }
        if(isVerifiedEp007WorkerContinuation(request)||isVerifiedEp007Shot02WorkerContinuation(request)||isVerifiedEp007Shot03WorkerContinuation(request)||isVerifiedEp007Shot04WorkerContinuation(request)||isVerifiedEp007Shot05WorkerContinuation(request)||isVerifiedEp007Shot06WorkerContinuation(request)){
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("continuation","EP007_DIRECTOR_APPROVED_SOURCE_PINNED_SHOT_RENDER"));
            chain.doFilter(request,response);return;
        }
        if (isVerifiedEp005Shot12WorkerContinuation(request) || isVerifiedEp005Shot11WorkerContinuation(request) || isVerifiedEp005Shot10WorkerContinuation(request) || isVerifiedEp005Shot09WorkerContinuation(request) || isVerifiedEp005Shot08WorkerContinuation(request) || isVerifiedEp005Shot07WorkerContinuation(request) || isVerifiedEp005Shot06WorkerContinuation(request) || isVerifiedEp005Shot05WorkerContinuation(request) || isVerifiedEp005Shot04WorkerContinuation(request) || isVerifiedEp005Shot03WorkerContinuation(request) || isVerifiedEp005Shot02WorkerContinuation(request) || isVerifiedEp005WorkerContinuation(request)) {
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("continuation","EP005_DIRECTOR_APPROVED_SOURCE_PINNED_SHOT_RENDER"));
            chain.doFilter(request,response);return;
        }
        if (isVerifiedEp004WorkerContinuation(request)) {
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",
                    Map.of("continuation", "EP004_DIRECTOR_APPROVED_SOURCE_PINNED_SHOT_RENDER"));
            chain.doFilter(request, response);
            return;
        }
        if (isVerifiedFactoryWorkerContinuation(request)) {
            request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",
                    Map.of("continuation", "FACTORY_DIRECTOR_AUTHORIZED_RENDER"));
            chain.doFilter(request, response);
            return;
        }
        String scope = scopeFor(path);
        String action = (request.getMethod() + "_" + path.replaceAll("[^A-Za-z0-9]+", "_"))
                .toUpperCase(Locale.ROOT);
        Map<String, Object> result;
        try {
            UUID episodeId = episodeFor(request);
            result = memory.preflight(scope, action, episodeId);
        } catch (ResponseStatusException ex) {
            reject(response, ex.getStatusCode().value(), "GLOBAL_CREATION_PREFLIGHT_BLOCKED", ex.getReason());
            return;
        } catch (Exception ex) {
            // Never continue on missing DB, missing policy, or a failed audit write.
            reject(response, HttpStatus.SERVICE_UNAVAILABLE.value(), "GLOBAL_CREATION_PREFLIGHT_UNAVAILABLE",
                    "Canonical rules and production memory could not be verified.");
            return;
        }
        request.setAttribute("MEDIA_OS_CREATION_PREFLIGHT", result);
        response.setHeader("X-MediaOS-Preflight", String.valueOf(result.get("auditId")));
        chain.doFilter(request, response);
    }

    private boolean isVerifiedEp002WorkerContinuation(HttpServletRequest request) {
        if (jdbc == null) return false;
        String path = apiPath(request);
        if (!path.startsWith("/api/v1/remotion/renders/worker/")) return false;
        java.util.regex.Matcher callback = FINAL_REMOTION_CALLBACK.matcher(path);
        if (!callback.matches()) return false;
        String operation = callback.group(2);
        if (!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
                || ("fail".equals(operation) && "POST".equals(request.getMethod())))) return false;
        if (request.getHeader("X-MediaOS-Episode-Id") != null) return false;
        String worker = request.getHeader("X-Media-OS-Worker");
        if (worker == null || worker.isBlank()) return false;
        UUID renderId = UUID.fromString(callback.group(1));
        return jdbc.sql("""
                select exists (
                    select 1 from remotion_render r
                    join episode_shot_render_lineage lineage on lineage.remotion_render_id=r.id
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.status='RUNNING' and r.worker_id=:worker
                      and lineage.episode_key='EP002'
                      and (
                        (r.composition_id='EP002-SHOT01-DRAFT'
                          and lineage.shot_key='SHOT01'
                          and r.input_props->>'shotKey'='EP002_SHOT01'
                          and r.input_props->>'contractId' is not null
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'dependencySha256'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha)
                        or
                        (r.composition_id='EP002-SHOT02-CANDIDATE'
                          and lineage.shot_key='SHOT02'
                          and r.input_props->>'shotKey'='EP002_SHOT02'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT03-CANDIDATE'
                          and lineage.shot_key='SHOT03'
                          and r.input_props->>'shotKey'='EP002_SHOT03'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT04-CANDIDATE'
                          and lineage.shot_key='SHOT04'
                          and r.input_props->>'shotKey'='EP002_SHOT04'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT05-CANDIDATE'
                          and lineage.shot_key='SHOT05'
                          and r.input_props->>'shotKey'='EP002_SHOT05'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT06-CANDIDATE'
                          and lineage.shot_key='SHOT06'
                          and r.input_props->>'shotKey'='EP002_SHOT06'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT07-CANDIDATE'
                          and lineage.shot_key='SHOT07'
                          and r.input_props->>'shotKey'='EP002_SHOT07'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT08-CANDIDATE'
                          and lineage.shot_key='SHOT08'
                          and r.input_props->>'shotKey'='EP002_SHOT08'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT09-CANDIDATE'
                          and lineage.shot_key='SHOT09'
                          and r.input_props->>'shotKey'='EP002_SHOT09'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT10-CANDIDATE'
                          and lineage.shot_key='SHOT10'
                          and r.input_props->>'shotKey'='EP002_SHOT10'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                        or
                        (r.composition_id='EP002-SHOT11-CANDIDATE'
                          and lineage.shot_key='SHOT11'
                          and r.input_props->>'shotKey'='EP002_SHOT11'
                          and r.input_props->>'voiceTakeId'=lineage.preferred_take_id::text
                          and r.input_props->>'scriptRevision'=lineage.script_revision::text
                          and r.input_props->>'inputFingerprint'=lineage.dependency_sha256
                          and r.input_props->>'visualSourceSha'=lineage.visual_source_git_blob_sha
                          and r.input_props->>'expectedSourceCommit'=lineage.remotion_commit_sha)
                      )
                )
                """)
                .param("render", renderId)
                .param("project", RENDER_PROJECT_ID)
                .param("worker", worker.trim())
                .query(Boolean.class).single();
    }

    private boolean isVerifiedEp002MasterWorkerContinuation(HttpServletRequest request) {
        if (jdbc == null) return false;
        java.util.regex.Matcher callback = FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if (!callback.matches()) return false;
        String operation = callback.group(2);
        if (!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
                || ("fail".equals(operation) && "POST".equals(request.getMethod())))) return false;
        if (request.getHeader("X-MediaOS-Episode-Id") != null) return false;
        String worker = request.getHeader("X-Media-OS-Worker");
        String sourceSha = request.getHeader("X-Media-OS-Worker-Source-Sha");
        if (worker == null || worker.isBlank() || sourceSha == null
                || !sourceSha.matches("[a-f0-9]{40}")) return false;
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1 from remotion_render r
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.composition_id='EP002-DIRECTOR-MASTER'
                      and r.input_props->>'expectedSourceCommit'=:sha
                      and r.input_props->>'directorPaidCpuConfirmed'='true'
                      and (
                        r.input_props->>'masterMode' in
                          ('EXACT_DIRECTOR_APPROVED_STREAM_COPY','DIRECTOR_V2_60_FRAME_BREATHS','DIRECTOR_V3_EXACT_FRAME_MATCHED_SEAMS')
                        or (
                          r.input_props->>'masterMode'='DIRECTOR_V4_CLEAN_CUT_NO_BRIDGE'
                          and r.input_props->>'authorizationSource'='DIRECTOR_CHAT_2026_11_12_EP002_V4_CLEAN_CUT_UPDATED_SHOT10_ONE_RENDER'
                          and r.input_props->>'transitionProfile'='ZERO_ADDED_FRAMES_DIRECT_CUT'
                          and r.input_props->>'shot10RenderId'='96e427d2-b518-47c0-a287-59ea42cfab52'
                          and r.input_props->'sourceRenderIds'->>9='96e427d2-b518-47c0-a287-59ea42cfab52'
                          and r.input_props->>'breathingFramesPerSeam'='0'
                          and r.input_props->>'breathingSeams'='0'
                          and r.input_props->>'retimeSourceFrames'='false'
                          and r.duration_in_frames=23446
                        )
                      )
                      and jsonb_typeof(r.input_props->'sourceRenderIds')='array'
                      and jsonb_array_length(r.input_props->'sourceRenderIds')=11
                )
                """).param("render",UUID.fromString(callback.group(1)))
                .param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim()).param("sha",sourceSha)
                .query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot12WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT12-REUSE-FINALE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT12'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'=r.input_props->'previousReceipt'->>'renderId'
                     and r.input_props->>'previousSourceCommit'='428bee6dcab2f5995def651562e2726806a55810'
                     and exists(select 1 from remotion_render prior
                         where prior.id::text=r.input_props->>'previousRenderId' and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT11-DELIVERY-COST-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames between 600 and 9000
                           and prior.duration_in_frames::text=r.input_props->>'previousFrameCount'
                           and (prior.duration_in_frames-1)::text=r.input_props->>'previousLastEncodedFrame'
                           and prior.video_object_bytes::text=r.input_props->'previousReceipt'->>'videoBytes'
                           and prior.input_props->>'directorCpuApproved'='true' and prior.input_props->>'previewOnly'='false'
                           and prior.input_props->>'shotKey'='SHOT11'
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='428bee6dcab2f5995def651562e2726806a55810'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot11WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT11-DELIVERY-COST-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT11'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'=r.input_props->'previousReceipt'->>'renderId'
                     and r.input_props->>'previousSourceCommit'='3e7009e708193b0eb8fd50ba935b2dd44a8a18eb'
                     and exists(select 1 from remotion_render prior
                         where prior.id::text=r.input_props->>'previousRenderId' and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames between 600 and 9000
                           and prior.duration_in_frames::text=r.input_props->>'previousFrameCount'
                           and (prior.duration_in_frames-1)::text=r.input_props->>'previousLastEncodedFrame'
                           and prior.video_object_bytes::text=r.input_props->'previousReceipt'->>'videoBytes'
                           and prior.input_props->>'directorCpuApproved'='true' and prior.input_props->>'previewOnly'='false'
                           and prior.input_props->>'shotKey'='SHOT10'
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='3e7009e708193b0eb8fd50ba935b2dd44a8a18eb'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot10WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT10'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'=r.input_props->'previousReceipt'->>'renderId'
                     and r.input_props->>'previousSourceCommit'='b45162d77c6cad4781a664ae06202a044013ba8f'
                     and exists(select 1 from remotion_render prior
                         where prior.id::text=r.input_props->>'previousRenderId' and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames between 600 and 9000
                           and prior.duration_in_frames::text=r.input_props->>'previousFrameCount'
                           and (prior.duration_in_frames-1)::text=r.input_props->>'previousLastEncodedFrame'
                           and prior.video_object_bytes::text=r.input_props->'previousReceipt'->>'videoBytes'
                           and prior.input_props->>'directorCpuApproved'='true' and prior.input_props->>'previewOnly'='false'
                           and prior.input_props->>'shotKey'='SHOT09'
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='b45162d77c6cad4781a664ae06202a044013ba8f'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot09WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT09'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'=r.input_props->'previousReceipt'->>'renderId'
                     and r.input_props->>'previousSourceCommit'='9948c3e1d228a1c9dc0cde62d81b477d9732fe55'
                     and exists(select 1 from remotion_render prior
                         where prior.id::text=r.input_props->>'previousRenderId' and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames between 600 and 9000
                           and prior.duration_in_frames::text=r.input_props->>'previousFrameCount'
                           and (prior.duration_in_frames-1)::text=r.input_props->>'previousLastEncodedFrame'
                           and prior.video_object_bytes::text=r.input_props->'previousReceipt'->>'videoBytes'
                           and prior.input_props->>'directorCpuApproved'='true' and prior.input_props->>'previewOnly'='false'
                           and prior.input_props->>'shotKey'='SHOT08'
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='9948c3e1d228a1c9dc0cde62d81b477d9732fe55'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot08WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT08'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='c53ac399-d60b-4a1c-aa2e-429c06fd6688'
                     and r.input_props->>'previousSourceCommit'='ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1'
                     and exists(select 1 from remotion_render prior
                         where prior.id='c53ac399-d60b-4a1c-aa2e-429c06fd6688'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1730 and prior.video_object_bytes=6405303
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot07WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT07'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='0fe022bd-4142-4ddd-8069-4bba604b7d5f'
                     and r.input_props->>'previousSourceCommit'='c321d8a97335b76d387a892413ccc8b32ff58539'
                     and exists(select 1 from remotion_render prior
                         where prior.id='0fe022bd-4142-4ddd-8069-4bba604b7d5f'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1728
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='c321d8a97335b76d387a892413ccc8b32ff58539'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot06WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT06'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='70d0641e-df98-4c7a-933c-3d342ccdecfb'
                     and r.input_props->>'previousSourceCommit'='0634a96bb1e57a99bbc043d2c8835e7585555701'
                     and exists(select 1 from remotion_render prior
                         where prior.id='70d0641e-df98-4c7a-933c-3d342ccdecfb'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1745
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='0634a96bb1e57a99bbc043d2c8835e7585555701'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot05WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT05'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='b3962798-aee2-41f1-9dda-9ff10394424e'
                     and r.input_props->>'previousSourceCommit'='ccdc01ac2558da2d288091d5441769df849e0136'
                     and exists(select 1 from remotion_render prior
                         where prior.id='b3962798-aee2-41f1-9dda-9ff10394424e'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1970
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='ccdc01ac2558da2d288091d5441769df849e0136'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot04WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT04'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='91c7c539-3d98-4462-b1f3-8cbc2930e52e'
                     and r.input_props->>'previousSourceCommit'='88ff029cfcf6d63f425e20c46aa5b08c914fa58e'
                     and exists(select 1 from remotion_render prior
                         where prior.id='91c7c539-3d98-4462-b1f3-8cbc2930e52e'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT03-COLD-CACHE-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1740
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='88ff029cfcf6d63f425e20c46aa5b08c914fa58e'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot03WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT03-COLD-CACHE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT03'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='a0b1c5cc-9c52-42b5-bc35-ca58d7df5076'
                     and r.input_props->>'previousSourceCommit'='989250d7e3bec7bdc35598b75ab77cdc92ea6e06'
                     and exists(select 1 from remotion_render prior
                         where prior.id='a0b1c5cc-9c52-42b5-bc35-ca58d7df5076'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1649
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='989250d7e3bec7bdc35598b75ab77cdc92ea6e06'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp005Shot02WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT02'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'previousRenderId'='9e9acdd9-7250-4bfe-85b9-7dbd880de694'
                     and r.input_props->>'previousSourceCommit'='ef7e1167b4ed00ad551c92fa502be79664ec0e6f'
                     and exists(select 1 from remotion_render prior
                         where prior.id='9e9acdd9-7250-4bfe-85b9-7dbd880de694'::uuid and prior.project_id=r.project_id
                           and prior.composition_id='EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL' and prior.status='SUCCEEDED'
                           and prior.duration_in_frames=1675
                           and prior.input_props->>'packageId'=r.input_props->>'packageId'
                           and prior.input_props->>'expectedSourceCommit'='ef7e1167b4ed00ad551c92fa502be79664ec0e6f'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256')
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp006WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP006-SHOT01-HUMAN-ACTION-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='cf58a18e7ea3ae68505052be5a87491a994e5644e22f26460db359c70a3f83a6'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP006' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='9fbb1869687168feef1ad75cf922760cd6a91d609038c21c6cfb5da98423ccbe'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP006' and p.source_sha256='cf58a18e7ea3ae68505052be5a87491a994e5644e22f26460db359c70a3f83a6'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp0072WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP0072-SHOT01-P2-V4-VISUAL'
                     and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'packageId'='9dac04aa-6177-4a24-8f82-3b76d9242c68'
                     and r.input_props->>'visualSha256'='358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f'
                     and exists(select 1 from production_preflight_audit a where a.id::text=r.input_props->>'preflightAuditId' and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT01_EP0072_RENDER')
                     and (:failureCallback=true or exists(select 1 from episode_package_import p join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT01'
                         join episode_package_voice_take t on t.shot_id=s.id and t.id::text=r.input_props->>'voiceTakeId'
                         where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.id::text=r.input_props->>'packageId' and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                         and t.revision::text=r.input_props->>'scriptRevision'
                         and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                         and t.id=(select c.take_id from episode_package_voice_choice c where c.shot_id=s.id and c.revision=t.revision order by c.selected_at desc,c.id desc limit 1)
                         and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256=r.input_props->>'audioSha256'
                         and t.audio_object_key is not null and t.audio_size_bytes between 512 and 25165824
                         and t.generated_alignment->>'mediaos_spoken_script_sha256'='1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029'
                         and ((t.content_type='audio/wav' and t.output_format like 'wav%') or (t.content_type='audio/mpeg' and t.output_format like 'mp3%'))
                         and ceil(t.duration_seconds*30)=r.duration_in_frames
                         and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))))
                     and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).param("failureCallback","fail".equals(operation)).query(Boolean.class).single());
    }

    private boolean isVerifiedEp0072Shot02WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP0072-SHOT02-P1-C03-V1-VISUAL'
                     and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'packageId'='9dac04aa-6177-4a24-8f82-3b76d9242c68'
                     and r.input_props->>'visualContract'='P1-C03-V1'
                     and (:failureCallback=true or (not exists(select 1 from episode_director_shot_lock l where l.package_id::text=r.input_props->>'packageId' and l.shot_key='SHOT02')
                     and r.input_props->>'previousRenderId'='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4'
                     and r.input_props->>'previousSourceCommit'='8c17ae141f970610c1299475aab00ca82458b91e'
                     and r.input_props->>'previousFrameCount'='929' and r.input_props->>'previousLastEncodedFrame'='928'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}    private boolean isVerifiedEp007WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT01-RSA-TRUST-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='83b9d324e2c90f45021dc75901405653382f46fc075053d131eb37e6ae596622'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot02WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT02'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='2f63594b16b2f4b2622c240d70240aa472d03e9ae09dd0581ded2568fd598184'
                     and r.input_props->>'previousRenderId'='5938d36f-14c2-4baa-af4b-9127a9ddab14'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot03WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT03-PUBLIC-KEY-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT03'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='a6ca4c7f70799b04f101cd9518f7affd9b51e6b6a6b09cd2951635481893d068'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='c75e250899ecf8d6963bada1ea57a972d6b4ced5'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot04WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT04-RSA-MATH-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT04'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='c40a07df43a6d5c4dd27c3c070c961c3c67a0bc81d093ce77ecec499ef3a6c86'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='fd23437de4d2c0acaf7823c0062ee03f1ceb0f22'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }


    private boolean isVerifiedEp007Shot05WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT05-RSA-SCALE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT05'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='82d486de6defb103ec16a02f24eff005a549a31be1e6119264ce280c15453303'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='bfefc24ac2831558f87392a5fb5f33345ca7b1ea'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }



    private boolean isVerifiedEp007Shot06WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT06-AUTHENTICATION-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT06'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='5b855a17bef6f26834f4a0fdd2a47bbb68f57af59bdd4dc3b56d58549dd343da'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='b20d9386b269049c673ac2051236d3ccc13f55f8'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }




    private boolean isVerifiedEp005WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp004WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1 from remotion_render r
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.composition_id in ('EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL',
                                               'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL',
                                               'EP004-SHOT06-SERVER-FLEET-V1-VISUAL',
                                               'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL',
                                               'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL',
                                               'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL',
                                                'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL',
                                                 'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL',
                                                 'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL',
                                                 'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL',
                                                 'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL',
                                                 'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL')
                      and r.profile='REVIEW' and r.width=1920 and r.height=1080
                      and r.fps=30 and r.duration_in_frames between 600 and 9000
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.input_props->>'expectedSourceCommit'=:sourceSha
                      and r.input_props->>'sourceSha256'
                          ='a47b5d2af200014828089bcfb0812017970a8ecfe623cefc67456359af4fe365'
                      and r.input_props->>'directorCpuApproved'='true'
                      and r.input_props->>'previewOnly'='false'
                      and r.input_props->>'voiceTakeId' is not null
                      and r.input_props->>'packageId' is not null
                      and r.input_props->>'renderRequestId' is not null
                      and (r.composition_id<>'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT02'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT03'
                          and r.input_props->>'previousRenderId'='20758da0-46f9-4973-9ef8-ec93eb437a5a'
                          and r.input_props->>'previousSourceCommit'='714d7c31affb84793780eee42bc5062387b069a7'
                          and r.input_props->>'previousFrameCount'='2124'
                          and r.input_props->>'previousLastEncodedFrame'='2123'
                          and r.input_props->>'worldStartFrame'='4123'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'previousShot02Props')='object'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT04'
                          and r.input_props->>'breathFrames'='72'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and exists(select 1 from episode_director_shot_lock previousLock
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT03'
                              and previousLock.render_id::text=
                                  r.input_props->>'previousRenderId')))
                      and (r.composition_id<>'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT05'
                          and r.input_props->>'breathFrames'='72'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and jsonb_typeof(r.input_props->'previousShot04Props')='object'
                          and r.input_props->'previousShot04Props'->>'shotKey'='SHOT04'
                          and r.input_props->'previousShot04Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT04'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT06'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='38162e2a-3bc2-4c07-80d8-fa445cdc5e8d'
                          and r.input_props->>'previousSourceCommit'='1766ff8391b81c928acae0578cfebcae73d7a1b1'
                          and r.input_props->>'previousFrameCount'='2573'
                          and r.input_props->>'previousLastEncodedFrame'='2572'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT06'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'previousShot05Props')='object'
                          and r.input_props->'previousShot05Props'->>'shotKey'='SHOT05'
                          and r.input_props->'previousShot05Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT05'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT07'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='2b68bda7-8f0d-471f-a2d5-78e5765ac63e'
                          and r.input_props->>'previousSourceCommit'='cf0945e58f4e420c744d0006b665d9bc7edff97d'
                          and r.input_props->>'previousFrameCount'='2373'
                          and r.input_props->>'previousLastEncodedFrame'='2372'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT07'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot06Props')='object'
                          and r.input_props->'previousShot06Props'->>'shotKey'='SHOT06'
                          and r.input_props->'previousShot06Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT06'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT08'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c51cbbda-f832-4c46-8a37-cc3116f50e1f'
                          and r.input_props->>'previousSourceCommit'='232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56'
                          and r.input_props->>'previousFrameCount'='2606'
                          and r.input_props->>'previousLastEncodedFrame'='2605'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT08'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot07Props')='object'
                          and r.input_props->'previousShot07Props'->>'shotKey'='SHOT07'
                          and r.input_props->'previousShot07Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT07'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT09'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a6625262-8567-4d14-993e-6d83816b2272'
                          and r.input_props->>'previousSourceCommit'='702da20aeaac0b60b12048395d61287d57796bda'
                          and r.input_props->>'previousFrameCount'='2719'
                          and r.input_props->>'previousLastEncodedFrame'='2718'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT09'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=11
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot08Props')='object'
                          and r.input_props->'previousShot08Props'->>'shotKey'='SHOT08'
                          and r.input_props->'previousShot08Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT08'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT10'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='e9a8aa58-61e3-4739-a4c1-32efd13d5426'
                          and r.input_props->>'previousSourceCommit'='85efc3127dc9e40accbee0bea44e9309395e64bb'
                          and r.input_props->>'previousFrameCount'='2457'
                          and r.input_props->>'previousLastEncodedFrame'='2456'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT10'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot09Props')='object'
                          and r.input_props->'previousShot09Props'->>'shotKey'='SHOT09'
                          and r.input_props->'previousShot09Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT09'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT11'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='bc8ff415-a943-447c-a883-25751462d8a9'
                          and r.input_props->>'previousSourceCommit'='636e13f05dd26184c88ad13e15e827aa3dc31aff'
                          and r.input_props->>'previousFrameCount'='2059'
                          and r.input_props->>'previousLastEncodedFrame'='2058'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT11'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot10Props')='object'
                          and r.input_props->'previousShot10Props'->>'shotKey'='SHOT10'
                          and r.input_props->'previousShot10Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT10'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT12'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a20700eb-ed28-4136-a26c-d25554e53cd5'
                          and r.input_props->>'previousSourceCommit'='61bc9e27b686201fdd8102b009d7cc33ed89ef16'
                          and r.input_props->>'previousFrameCount'='2637'
                          and r.input_props->>'previousLastEncodedFrame'='2636'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT12'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot11Props')='object'
                          and r.input_props->'previousShot11Props'->>'shotKey'='SHOT11'
                          and r.input_props->'previousShot11Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT11'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT13'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='9728581f-632b-421f-b004-f96281b00569'
                          and r.input_props->>'previousSourceCommit'='00d06593da7c6d8893618f2d90daaba0a3de725f'
                          and r.input_props->>'previousFrameCount'='2613'
                          and r.input_props->>'previousLastEncodedFrame'='2612'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT13'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=5
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot12Props')='object'
                          and r.input_props->'previousShot12Props'->>'shotKey'='SHOT12'
                          and r.input_props->'previousShot12Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT12'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT14'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c9eb0abc-ef56-42c7-8733-b47be4122384'
                          and r.input_props->>'previousSourceCommit'='c97825b00ccdfec07a41737999def2e4c87feb24'
                          and r.input_props->>'previousFrameCount'='2078'
                          and r.input_props->>'previousLastEncodedFrame'='2077'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT14'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=9
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot13Props')='object'
                          and r.input_props->'previousShot13Props'->>'shotKey'='SHOT13'
                          and r.input_props->'previousShot13Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT13'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT15'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='404832c1-0b7d-4de7-a95b-1971445d9a4d'
                          and r.input_props->>'previousSourceCommit'='e1158d874c63205bffb55e4ea6e0e011e667ea75'
                          and r.input_props->>'previousFrameCount'='2018'
                          and r.input_props->>'previousLastEncodedFrame'='2017'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT15'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot14Props')='object'
                          and r.input_props->'previousShot14Props'->>'shotKey'='SHOT14'
                          and r.input_props->'previousShot14Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT14'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                )
                """)
                .param("render",renderId).param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim()).param("sourceSha",sourceSha)
                .query(Boolean.class).single());
    }

    private boolean isVerifiedFactoryWorkerContinuation(HttpServletRequest request) {
        if (jdbc == null) return false;
        java.util.regex.Matcher callback = FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if (!callback.matches()) return false;
        String operation = callback.group(2);
        if (!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
                || ("fail".equals(operation) && "POST".equals(request.getMethod())))) return false;
        if (request.getHeader("X-MediaOS-Episode-Id") != null) return false;
        String worker = request.getHeader("X-Media-OS-Worker");
        if (worker == null || worker.isBlank()) return false;
        UUID render = UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1
                    from remotion_render r
                    join episode_factory_production_run run
                      on run.id::text = r.input_props->>'runId'
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.composition_id in ('AT-FACTORY-SHOT',
                             'AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                      and run.verified_pr_commit=r.input_props->>'expectedSourceCommit'
                      and run.verified_source_digest=r.input_props->>'sourceDigest'
                      and (
                          (r.composition_id='AT-FACTORY-SHOT' and exists(
                              select 1 from episode_factory_shot shot
                              where shot.run_id=run.id
                                and shot.last_requested_render=r.id
                                and shot.shot_key=r.input_props->>'shotKey'
                                and shot.selected_take_id::text=r.input_props->>'voiceTakeId'
                          ))
                          or (r.composition_id in ('AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                              and exists(
                                  select 1 from episode_factory_output_plan output
                                  where output.run_id=run.id and output.render_id=r.id
                                    and output.kind=case
                                        when r.composition_id='AT-FACTORY-MASTER'
                                          then 'MASTER' else 'SHORT' end
                              ))
                      )
                )
                """)
                .param("render",render)
                .param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim())
                .query(Boolean.class).single());
    }

    private String apiPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = request.getContextPath();
        return prefix != null && !prefix.isEmpty() && uri.startsWith(prefix)
                ? uri.substring(prefix.length()) : uri;
    }

    private UUID episodeFor(HttpServletRequest request) {
        String path = apiPath(request);
        String raw = request.getHeader("X-MediaOS-Episode-Id");
        UUID headerId = null;
        if (raw != null && !raw.isBlank()) {
            try {
                headerId = UUID.fromString(raw.trim());
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID.");
            }
        }

        // Worker final callbacks must use their persisted render's episode, not the
        // old single-episode fallback. A forged episode header cannot override it.
        java.util.regex.Matcher finalCpu = FINAL_REMOTION_CALLBACK.matcher(path);
        if (finalCpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Worker render episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(finalCpu.group(1));
            UUID episodeId = jdbc.sql("""
                    select episode_id from remotion_render
                    where id=:render and project_id=:project
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(UUID.class)
                    .optional()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "Remotion worker callback requires a stored episode-scoped render."));
            if (headerId != null && !headerId.equals(episodeId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Worker render episode and header disagree.");
            }
            return episodeId;
        }

        java.util.regex.Matcher splineGpu = LEGACY_SPLINE_GPU_CALLBACK.matcher(path);
        if (splineGpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Spline GPU episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(splineGpu.group(1));
            boolean legacyShot = jdbc.sql("""
                    select exists (
                      select 1 from spline_shot_render r
                      join production_job p on p.id=r.shot_id and p.project_id=r.project_id
                      where r.id=:render and r.project_id=:project
                        and p.task_type='CREATE_RUNTIME_SHOT_V1'
                    )
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(Boolean.class).single();
            if (!legacyShot) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Spline GPU callback is not linked to a verified legacy EP001 render.");
            }
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy Spline GPU callback cannot target another episode.");
            }
            return ProductionOverviewService.EPISODE_ID;
        }

        // New episode workspace URLs are the source of identity. Never trust a
        // conflicting header and never let a missing header fall back to EP001.
        java.util.regex.Matcher match = java.util.regex.Pattern
                .compile("^/api/v1/episodes/([^/]+)(?:/.*)?$")
                .matcher(path);
        if (match.matches()) {
            UUID pathId;
            try {
                pathId = UUID.fromString(match.group(1));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID in URL.");
            }
            if (headerId != null && !headerId.equals(pathId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode ID header and URL disagree.");
            }
            return pathId;
        }

        // Creating a new episode is a project-level creation event. EP001 is
        // only the audit anchor; the new episode is not present in the DB yet.
        if (path.equals("/api/v1/episodes")
                || path.startsWith("/api/v1/episode-packages/")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode catalog creation is project-scoped.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // EP002 fixed-source creative feedback is a project-scoped Director review,
        // not an EP001 episode edit. The existing project audit anchor is used
        // only for global production-memory preflight; the stored feedback remains EP002.
        if (path.matches("^/api/v1/verification/runs/[0-9a-fA-F-]{36}/cancel$")
                || path.equals("/api/v1/verification/automation/arm")
                || path.equals("/api/v1/verification/automation/pause")
                || path.equals("/api/v1/verification/runs")
                || path.matches("^/api/v1/creative/episodes/EP002/voice-cue-review/SHOT(0[1-9]|1[01])$")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT02/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT03/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT04/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT05/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT06/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT07/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT08/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT09/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT10/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/master/render")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT11/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/visual-feedback")
                || path.equals("/api/v1/creative/episodes/EP002/visual-approvals")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/arm")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/pause")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/resume")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "EP002 creative feedback uses the project audit identity, not another episode UUID.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // Legacy routes still write EP001. Explicitly deny alternate IDs.
        if (headerId != null) {
            if (!ProductionOverviewService.EPISODE_ID.equals(headerId))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy route targets EP001; refusing cross-episode write.");
            return headerId;
        }
        if (!memory.hasSingleEpisode()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ambiguous episode routing. Explicit EP001 identity is required for legacy writes.");
        }
        return ProductionOverviewService.EPISODE_ID;
    }

    static String scopeFor(String path) {
        if (path.matches("^/api/v1/episodes/[^/]+/stages/(script|scene|research|voice|visual)(?:/.*)?$")) return "ALL";
        if (path.startsWith("/api/v1/voice") || path.startsWith("/api/v1/studio")) return "VOICE";
        if (path.startsWith("/api/v1/visual") || path.startsWith("/api/v1/remotion")
                || path.startsWith("/api/v1/spline") || path.startsWith("/api/v1/director-visual")) return "VISUAL";
        if (path.startsWith("/api/v1/creative/script") || path.startsWith("/api/v1/production-contract")
                || path.startsWith("/api/v1/locked-script") || path.startsWith("/api/v1/director-script")) return "SCRIPT";
        return "ALL";
    }

    private void reject(HttpServletResponse response, int status, String code, String detail) throws IOException {
        if (response.isCommitted()) return;
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), Map.of(
                "error", code,
                "message", detail == null ? "Creation context check failed." : detail,
                "passed", false
        ));
    }
}



                     and exists(select 1 from episode_director_shot_lock l join remotion_render prior on prior.id=l.render_id
                         where l.package_id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and l.package_id::text=r.input_props->>'packageId'
                           and l.shot_key='SHOT01' and l.render_id='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4'::uuid
                           and prior.project_id='11111111-1111-1111-1111-111111111111'::uuid and prior.episode_id is null
                           and prior.composition_id='EP0072-SHOT01-P2-V4-VISUAL' and prior.profile='REVIEW' and prior.status='SUCCEEDED'
                           and prior.width=1920 and prior.height=1080 and prior.fps=30 and prior.duration_in_frames=929
                           and prior.input_props->>'expectedSourceCommit'='8c17ae141f970610c1299475aab00ca82458b91e'
                           and prior.input_props->>'packageId'=l.package_id::text and prior.input_props->>'sourceSha256'='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                           and prior.input_props->>'episodeKey'='EP0072' and prior.input_props->>'shotKey'='SHOT01'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256'
                           and prior.video_object_key='mediaos/media/video/v1/f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4.mp4'
                           and prior.video_object_bytes between 1024 and 33554432)))
                     and exists(select 1 from production_preflight_audit a where a.id::text=r.input_props->>'preflightAuditId' and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT02_EP0072_RENDER')
                     and (:failureCallback=true or exists(select 1 from episode_package_import p join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT02'
                         join episode_package_voice_take t on t.shot_id=s.id and t.id::text=r.input_props->>'voiceTakeId'
                         where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.id::text=r.input_props->>'packageId' and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                         and t.revision::text=r.input_props->>'scriptRevision'
                         and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                         and t.id=(select c.take_id from episode_package_voice_choice c where c.shot_id=s.id and c.revision=t.revision order by c.selected_at desc,c.id desc limit 1)
                         and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256=r.input_props->>'audioSha256'
                         and t.audio_object_key is not null and t.audio_size_bytes between 512 and 25165824
                         and t.generated_alignment->>'mediaos_spoken_script_sha256'='f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664'
                         and ((t.content_type='audio/wav' and t.output_format like 'wav%') or (t.content_type='audio/mpeg' and t.output_format like 'mp3%'))
                         and ceil(t.duration_seconds*30)=r.duration_in_frames
                         and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))))
                     and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'='SHOT02'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}    private boolean isVerifiedEp007WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT01-RSA-TRUST-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='83b9d324e2c90f45021dc75901405653382f46fc075053d131eb37e6ae596622'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot02WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT02'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='2f63594b16b2f4b2622c240d70240aa472d03e9ae09dd0581ded2568fd598184'
                     and r.input_props->>'previousRenderId'='5938d36f-14c2-4baa-af4b-9127a9ddab14'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot03WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT03-PUBLIC-KEY-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT03'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='a6ca4c7f70799b04f101cd9518f7affd9b51e6b6a6b09cd2951635481893d068'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='c75e250899ecf8d6963bada1ea57a972d6b4ced5'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot04WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT04-RSA-MATH-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT04'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='c40a07df43a6d5c4dd27c3c070c961c3c67a0bc81d093ce77ecec499ef3a6c86'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='fd23437de4d2c0acaf7823c0062ee03f1ceb0f22'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }


    private boolean isVerifiedEp007Shot05WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT05-RSA-SCALE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT05'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='82d486de6defb103ec16a02f24eff005a549a31be1e6119264ce280c15453303'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='bfefc24ac2831558f87392a5fb5f33345ca7b1ea'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }



    private boolean isVerifiedEp007Shot06WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT06-AUTHENTICATION-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT06'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='5b855a17bef6f26834f4a0fdd2a47bbb68f57af59bdd4dc3b56d58549dd343da'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='b20d9386b269049c673ac2051236d3ccc13f55f8'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }




    private boolean isVerifiedEp005WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp004WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1 from remotion_render r
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.composition_id in ('EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL',
                                               'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL',
                                               'EP004-SHOT06-SERVER-FLEET-V1-VISUAL',
                                               'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL',
                                               'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL',
                                               'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL',
                                                'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL',
                                                 'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL',
                                                 'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL',
                                                 'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL',
                                                 'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL',
                                                 'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL')
                      and r.profile='REVIEW' and r.width=1920 and r.height=1080
                      and r.fps=30 and r.duration_in_frames between 600 and 9000
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.input_props->>'expectedSourceCommit'=:sourceSha
                      and r.input_props->>'sourceSha256'
                          ='a47b5d2af200014828089bcfb0812017970a8ecfe623cefc67456359af4fe365'
                      and r.input_props->>'directorCpuApproved'='true'
                      and r.input_props->>'previewOnly'='false'
                      and r.input_props->>'voiceTakeId' is not null
                      and r.input_props->>'packageId' is not null
                      and r.input_props->>'renderRequestId' is not null
                      and (r.composition_id<>'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT02'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT03'
                          and r.input_props->>'previousRenderId'='20758da0-46f9-4973-9ef8-ec93eb437a5a'
                          and r.input_props->>'previousSourceCommit'='714d7c31affb84793780eee42bc5062387b069a7'
                          and r.input_props->>'previousFrameCount'='2124'
                          and r.input_props->>'previousLastEncodedFrame'='2123'
                          and r.input_props->>'worldStartFrame'='4123'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'previousShot02Props')='object'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT04'
                          and r.input_props->>'breathFrames'='72'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and exists(select 1 from episode_director_shot_lock previousLock
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT03'
                              and previousLock.render_id::text=
                                  r.input_props->>'previousRenderId')))
                      and (r.composition_id<>'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT05'
                          and r.input_props->>'breathFrames'='72'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and jsonb_typeof(r.input_props->'previousShot04Props')='object'
                          and r.input_props->'previousShot04Props'->>'shotKey'='SHOT04'
                          and r.input_props->'previousShot04Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT04'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT06'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='38162e2a-3bc2-4c07-80d8-fa445cdc5e8d'
                          and r.input_props->>'previousSourceCommit'='1766ff8391b81c928acae0578cfebcae73d7a1b1'
                          and r.input_props->>'previousFrameCount'='2573'
                          and r.input_props->>'previousLastEncodedFrame'='2572'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT06'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'previousShot05Props')='object'
                          and r.input_props->'previousShot05Props'->>'shotKey'='SHOT05'
                          and r.input_props->'previousShot05Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT05'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT07'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='2b68bda7-8f0d-471f-a2d5-78e5765ac63e'
                          and r.input_props->>'previousSourceCommit'='cf0945e58f4e420c744d0006b665d9bc7edff97d'
                          and r.input_props->>'previousFrameCount'='2373'
                          and r.input_props->>'previousLastEncodedFrame'='2372'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT07'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot06Props')='object'
                          and r.input_props->'previousShot06Props'->>'shotKey'='SHOT06'
                          and r.input_props->'previousShot06Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT06'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT08'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c51cbbda-f832-4c46-8a37-cc3116f50e1f'
                          and r.input_props->>'previousSourceCommit'='232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56'
                          and r.input_props->>'previousFrameCount'='2606'
                          and r.input_props->>'previousLastEncodedFrame'='2605'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT08'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot07Props')='object'
                          and r.input_props->'previousShot07Props'->>'shotKey'='SHOT07'
                          and r.input_props->'previousShot07Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT07'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT09'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a6625262-8567-4d14-993e-6d83816b2272'
                          and r.input_props->>'previousSourceCommit'='702da20aeaac0b60b12048395d61287d57796bda'
                          and r.input_props->>'previousFrameCount'='2719'
                          and r.input_props->>'previousLastEncodedFrame'='2718'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT09'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=11
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot08Props')='object'
                          and r.input_props->'previousShot08Props'->>'shotKey'='SHOT08'
                          and r.input_props->'previousShot08Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT08'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT10'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='e9a8aa58-61e3-4739-a4c1-32efd13d5426'
                          and r.input_props->>'previousSourceCommit'='85efc3127dc9e40accbee0bea44e9309395e64bb'
                          and r.input_props->>'previousFrameCount'='2457'
                          and r.input_props->>'previousLastEncodedFrame'='2456'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT10'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot09Props')='object'
                          and r.input_props->'previousShot09Props'->>'shotKey'='SHOT09'
                          and r.input_props->'previousShot09Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT09'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT11'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='bc8ff415-a943-447c-a883-25751462d8a9'
                          and r.input_props->>'previousSourceCommit'='636e13f05dd26184c88ad13e15e827aa3dc31aff'
                          and r.input_props->>'previousFrameCount'='2059'
                          and r.input_props->>'previousLastEncodedFrame'='2058'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT11'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot10Props')='object'
                          and r.input_props->'previousShot10Props'->>'shotKey'='SHOT10'
                          and r.input_props->'previousShot10Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT10'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT12'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a20700eb-ed28-4136-a26c-d25554e53cd5'
                          and r.input_props->>'previousSourceCommit'='61bc9e27b686201fdd8102b009d7cc33ed89ef16'
                          and r.input_props->>'previousFrameCount'='2637'
                          and r.input_props->>'previousLastEncodedFrame'='2636'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT12'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot11Props')='object'
                          and r.input_props->'previousShot11Props'->>'shotKey'='SHOT11'
                          and r.input_props->'previousShot11Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT11'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT13'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='9728581f-632b-421f-b004-f96281b00569'
                          and r.input_props->>'previousSourceCommit'='00d06593da7c6d8893618f2d90daaba0a3de725f'
                          and r.input_props->>'previousFrameCount'='2613'
                          and r.input_props->>'previousLastEncodedFrame'='2612'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT13'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=5
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot12Props')='object'
                          and r.input_props->'previousShot12Props'->>'shotKey'='SHOT12'
                          and r.input_props->'previousShot12Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT12'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT14'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c9eb0abc-ef56-42c7-8733-b47be4122384'
                          and r.input_props->>'previousSourceCommit'='c97825b00ccdfec07a41737999def2e4c87feb24'
                          and r.input_props->>'previousFrameCount'='2078'
                          and r.input_props->>'previousLastEncodedFrame'='2077'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT14'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=9
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot13Props')='object'
                          and r.input_props->'previousShot13Props'->>'shotKey'='SHOT13'
                          and r.input_props->'previousShot13Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT13'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT15'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='404832c1-0b7d-4de7-a95b-1971445d9a4d'
                          and r.input_props->>'previousSourceCommit'='e1158d874c63205bffb55e4ea6e0e011e667ea75'
                          and r.input_props->>'previousFrameCount'='2018'
                          and r.input_props->>'previousLastEncodedFrame'='2017'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT15'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot14Props')='object'
                          and r.input_props->'previousShot14Props'->>'shotKey'='SHOT14'
                          and r.input_props->'previousShot14Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT14'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                )
                """)
                .param("render",renderId).param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim()).param("sourceSha",sourceSha)
                .query(Boolean.class).single());
    }

    private boolean isVerifiedFactoryWorkerContinuation(HttpServletRequest request) {
        if (jdbc == null) return false;
        java.util.regex.Matcher callback = FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if (!callback.matches()) return false;
        String operation = callback.group(2);
        if (!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
                || ("fail".equals(operation) && "POST".equals(request.getMethod())))) return false;
        if (request.getHeader("X-MediaOS-Episode-Id") != null) return false;
        String worker = request.getHeader("X-Media-OS-Worker");
        if (worker == null || worker.isBlank()) return false;
        UUID render = UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1
                    from remotion_render r
                    join episode_factory_production_run run
                      on run.id::text = r.input_props->>'runId'
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.composition_id in ('AT-FACTORY-SHOT',
                             'AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                      and run.verified_pr_commit=r.input_props->>'expectedSourceCommit'
                      and run.verified_source_digest=r.input_props->>'sourceDigest'
                      and (
                          (r.composition_id='AT-FACTORY-SHOT' and exists(
                              select 1 from episode_factory_shot shot
                              where shot.run_id=run.id
                                and shot.last_requested_render=r.id
                                and shot.shot_key=r.input_props->>'shotKey'
                                and shot.selected_take_id::text=r.input_props->>'voiceTakeId'
                          ))
                          or (r.composition_id in ('AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                              and exists(
                                  select 1 from episode_factory_output_plan output
                                  where output.run_id=run.id and output.render_id=r.id
                                    and output.kind=case
                                        when r.composition_id='AT-FACTORY-MASTER'
                                          then 'MASTER' else 'SHORT' end
                              ))
                      )
                )
                """)
                .param("render",render)
                .param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim())
                .query(Boolean.class).single());
    }

    private String apiPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = request.getContextPath();
        return prefix != null && !prefix.isEmpty() && uri.startsWith(prefix)
                ? uri.substring(prefix.length()) : uri;
    }

    private UUID episodeFor(HttpServletRequest request) {
        String path = apiPath(request);
        String raw = request.getHeader("X-MediaOS-Episode-Id");
        UUID headerId = null;
        if (raw != null && !raw.isBlank()) {
            try {
                headerId = UUID.fromString(raw.trim());
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID.");
            }
        }

        // Worker final callbacks must use their persisted render's episode, not the
        // old single-episode fallback. A forged episode header cannot override it.
        java.util.regex.Matcher finalCpu = FINAL_REMOTION_CALLBACK.matcher(path);
        if (finalCpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Worker render episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(finalCpu.group(1));
            UUID episodeId = jdbc.sql("""
                    select episode_id from remotion_render
                    where id=:render and project_id=:project
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(UUID.class)
                    .optional()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "Remotion worker callback requires a stored episode-scoped render."));
            if (headerId != null && !headerId.equals(episodeId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Worker render episode and header disagree.");
            }
            return episodeId;
        }

        java.util.regex.Matcher splineGpu = LEGACY_SPLINE_GPU_CALLBACK.matcher(path);
        if (splineGpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Spline GPU episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(splineGpu.group(1));
            boolean legacyShot = jdbc.sql("""
                    select exists (
                      select 1 from spline_shot_render r
                      join production_job p on p.id=r.shot_id and p.project_id=r.project_id
                      where r.id=:render and r.project_id=:project
                        and p.task_type='CREATE_RUNTIME_SHOT_V1'
                    )
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(Boolean.class).single();
            if (!legacyShot) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Spline GPU callback is not linked to a verified legacy EP001 render.");
            }
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy Spline GPU callback cannot target another episode.");
            }
            return ProductionOverviewService.EPISODE_ID;
        }

        // New episode workspace URLs are the source of identity. Never trust a
        // conflicting header and never let a missing header fall back to EP001.
        java.util.regex.Matcher match = java.util.regex.Pattern
                .compile("^/api/v1/episodes/([^/]+)(?:/.*)?$")
                .matcher(path);
        if (match.matches()) {
            UUID pathId;
            try {
                pathId = UUID.fromString(match.group(1));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID in URL.");
            }
            if (headerId != null && !headerId.equals(pathId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode ID header and URL disagree.");
            }
            return pathId;
        }

        // Creating a new episode is a project-level creation event. EP001 is
        // only the audit anchor; the new episode is not present in the DB yet.
        if (path.equals("/api/v1/episodes")
                || path.startsWith("/api/v1/episode-packages/")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode catalog creation is project-scoped.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // EP002 fixed-source creative feedback is a project-scoped Director review,
        // not an EP001 episode edit. The existing project audit anchor is used
        // only for global production-memory preflight; the stored feedback remains EP002.
        if (path.matches("^/api/v1/verification/runs/[0-9a-fA-F-]{36}/cancel$")
                || path.equals("/api/v1/verification/automation/arm")
                || path.equals("/api/v1/verification/automation/pause")
                || path.equals("/api/v1/verification/runs")
                || path.matches("^/api/v1/creative/episodes/EP002/voice-cue-review/SHOT(0[1-9]|1[01])$")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT02/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT03/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT04/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT05/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT06/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT07/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT08/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT09/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT10/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/master/render")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT11/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/visual-feedback")
                || path.equals("/api/v1/creative/episodes/EP002/visual-approvals")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/arm")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/pause")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/resume")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "EP002 creative feedback uses the project audit identity, not another episode UUID.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // Legacy routes still write EP001. Explicitly deny alternate IDs.
        if (headerId != null) {
            if (!ProductionOverviewService.EPISODE_ID.equals(headerId))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy route targets EP001; refusing cross-episode write.");
            return headerId;
        }
        if (!memory.hasSingleEpisode()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ambiguous episode routing. Explicit EP001 identity is required for legacy writes.");
        }
        return ProductionOverviewService.EPISODE_ID;
    }

    static String scopeFor(String path) {
        if (path.matches("^/api/v1/episodes/[^/]+/stages/(script|scene|research|voice|visual)(?:/.*)?$")) return "ALL";
        if (path.startsWith("/api/v1/voice") || path.startsWith("/api/v1/studio")) return "VOICE";
        if (path.startsWith("/api/v1/visual") || path.startsWith("/api/v1/remotion")
                || path.startsWith("/api/v1/spline") || path.startsWith("/api/v1/director-visual")) return "VISUAL";
        if (path.startsWith("/api/v1/creative/script") || path.startsWith("/api/v1/production-contract")
                || path.startsWith("/api/v1/locked-script") || path.startsWith("/api/v1/director-script")) return "SCRIPT";
        return "ALL";
    }

    private void reject(HttpServletResponse response, int status, String code, String detail) throws IOException {
        if (response.isCommitted()) return;
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), Map.of(
                "error", code,
                "message", detail == null ? "Creation context check failed." : detail,
                "passed", false
        ));
    }
}

                      and r.input_props->>'narrationSha256'='f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).param("failureCallback","fail".equals(operation)).query(Boolean.class).single());
    }

    private boolean isVerifiedEp0072Shot03WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL'
                     and r.input_props->>'renderPurpose'='DIRECTOR_REVIEW'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 55 and 9054
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'packageId'='9dac04aa-6177-4a24-8f82-3b76d9242c68'
                     and r.input_props->>'visualContract'='LOCAL-TRUST-V1'
                     and (:failureCallback=true or (not exists(select 1 from episode_director_shot_lock l where l.package_id::text=r.input_props->>'packageId' and l.shot_key='SHOT03')
                     and r.input_props->>'previousRenderId'='2c67e4b3-45e2-4fc5-a479-a233ba4005ec'
                     and r.input_props->>'previousSourceCommit'='6d05981aba95d94a7a4d7468763fdc578f796a04'
                     and r.input_props->>'previousFrameCount'='1594' and r.input_props->>'previousLastEncodedFrame'='1593'
                     and r.input_props->>'previousVideoSha256'='facb82054e666f068315b3e694e8a3fa232cbdeea32dfb801cadbe832186e90a' and r.input_props->>'previousPngSha256'='9eb3c672299b76b18dbfa946effc4604c60c1c4325d2ffdc370f9e7a42ffd063' and r.input_props->>'audioOffsetFrames'='54'


                     and exists(select 1 from episode_director_shot_lock l join remotion_render prior on prior.id=l.render_id
                         where l.package_id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and l.package_id::text=r.input_props->>'packageId'
                           and l.shot_key='SHOT02' and l.render_id='2c67e4b3-45e2-4fc5-a479-a233ba4005ec'::uuid
                           and prior.project_id='11111111-1111-1111-1111-111111111111'::uuid and prior.episode_id is null
                           and prior.composition_id='EP0072-SHOT02-P1-C03-V1-VISUAL' and prior.profile='REVIEW' and prior.status='SUCCEEDED'
                           and prior.width=1920 and prior.height=1080 and prior.fps=30 and prior.duration_in_frames=1594
                           and prior.input_props->>'expectedSourceCommit'='6d05981aba95d94a7a4d7468763fdc578f796a04'
                           and prior.input_props->>'packageId'=l.package_id::text and prior.input_props->>'sourceSha256'='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                           and prior.input_props->>'episodeKey'='EP0072' and prior.input_props->>'shotKey'='SHOT02'
                         and prior.input_props->>'visualContract'='P1-C03-V1' and prior.input_props->>'narrationSha256'='f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664'
                           and prior.video_sha256=r.input_props->>'previousVideoSha256'
                           and prior.video_object_key='mediaos/media/video/v1/2c67e4b3-45e2-4fc5-a479-a233ba4005ec.mp4'
                           and prior.video_object_bytes=6781914)))
                     and exists(select 1 from production_preflight_audit a where a.id::text=r.input_props->>'preflightAuditId' and a.passed=true and a.action_key='POST__API_V1_EPISODE_PACKAGES_9DAC04AA_6177_4A24_8F82_3B76D9242C68_SHOTS_SHOT03_EP0072_RENDER')
                     and (:failureCallback=true or exists(select 1 from episode_package_import p join episode_package_shot s on s.package_id=p.id and s.shot_key='SHOT03'
                         join episode_package_voice_take t on t.shot_id=s.id and t.id::text=r.input_props->>'voiceTakeId'
                         where p.id='9dac04aa-6177-4a24-8f82-3b76d9242c68'::uuid and p.id::text=r.input_props->>'packageId' and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'
                         and t.revision::text=r.input_props->>'scriptRevision'
                         and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                         and t.id=(select c.take_id from episode_package_voice_choice c where c.shot_id=s.id and c.revision=t.revision order by c.selected_at desc,c.id desc limit 1)
                         and t.storage_status='OBJECT_VERIFIED' and t.audio_sha256=r.input_props->>'audioSha256'
                         and t.audio_object_key is not null and t.audio_size_bytes between 512 and 25165824
                         and t.generated_alignment->>'mediaos_spoken_script_sha256'='9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82'
                         and ((t.content_type='audio/wav' and t.output_format like 'wav%') or (t.content_type='audio/mpeg' and t.output_format like 'mp3%'))
                         and ceil(t.duration_seconds*30)+54=r.duration_in_frames
                         and not exists(select 1 from episode_package_voice_request q where q.shot_id=s.id and q.status in ('IN_FLIGHT','UNCERTAIN'))))
                     and r.input_props->>'episodeKey'='EP0072' and r.input_props->>'shotKey'='SHOT03'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}    private boolean isVerifiedEp007WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT01-RSA-TRUST-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='83b9d324e2c90f45021dc75901405653382f46fc075053d131eb37e6ae596622'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot02WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT02'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='2f63594b16b2f4b2622c240d70240aa472d03e9ae09dd0581ded2568fd598184'
                     and r.input_props->>'previousRenderId'='5938d36f-14c2-4baa-af4b-9127a9ddab14'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot03WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT03-PUBLIC-KEY-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT03'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='a6ca4c7f70799b04f101cd9518f7affd9b51e6b6a6b09cd2951635481893d068'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='c75e250899ecf8d6963bada1ea57a972d6b4ced5'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot04WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT04-RSA-MATH-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT04'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='c40a07df43a6d5c4dd27c3c070c961c3c67a0bc81d093ce77ecec499ef3a6c86'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='fd23437de4d2c0acaf7823c0062ee03f1ceb0f22'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }


    private boolean isVerifiedEp007Shot05WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT05-RSA-SCALE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT05'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='82d486de6defb103ec16a02f24eff005a549a31be1e6119264ce280c15453303'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='bfefc24ac2831558f87392a5fb5f33345ca7b1ea'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }



    private boolean isVerifiedEp007Shot06WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT06-AUTHENTICATION-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT06'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='5b855a17bef6f26834f4a0fdd2a47bbb68f57af59bdd4dc3b56d58549dd343da'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='b20d9386b269049c673ac2051236d3ccc13f55f8'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }




    private boolean isVerifiedEp005WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp004WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1 from remotion_render r
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.composition_id in ('EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL',
                                               'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL',
                                               'EP004-SHOT06-SERVER-FLEET-V1-VISUAL',
                                               'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL',
                                               'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL',
                                               'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL',
                                                'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL',
                                                 'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL',
                                                 'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL',
                                                 'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL',
                                                 'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL',
                                                 'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL')
                      and r.profile='REVIEW' and r.width=1920 and r.height=1080
                      and r.fps=30 and r.duration_in_frames between 600 and 9000
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.input_props->>'expectedSourceCommit'=:sourceSha
                      and r.input_props->>'sourceSha256'
                          ='a47b5d2af200014828089bcfb0812017970a8ecfe623cefc67456359af4fe365'
                      and r.input_props->>'directorCpuApproved'='true'
                      and r.input_props->>'previewOnly'='false'
                      and r.input_props->>'voiceTakeId' is not null
                      and r.input_props->>'packageId' is not null
                      and r.input_props->>'renderRequestId' is not null
                      and (r.composition_id<>'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT02'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT03'
                          and r.input_props->>'previousRenderId'='20758da0-46f9-4973-9ef8-ec93eb437a5a'
                          and r.input_props->>'previousSourceCommit'='714d7c31affb84793780eee42bc5062387b069a7'
                          and r.input_props->>'previousFrameCount'='2124'
                          and r.input_props->>'previousLastEncodedFrame'='2123'
                          and r.input_props->>'worldStartFrame'='4123'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'previousShot02Props')='object'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT04'
                          and r.input_props->>'breathFrames'='72'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and exists(select 1 from episode_director_shot_lock previousLock
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT03'
                              and previousLock.render_id::text=
                                  r.input_props->>'previousRenderId')))
                      and (r.composition_id<>'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT05'
                          and r.input_props->>'breathFrames'='72'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and jsonb_typeof(r.input_props->'previousShot04Props')='object'
                          and r.input_props->'previousShot04Props'->>'shotKey'='SHOT04'
                          and r.input_props->'previousShot04Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT04'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT06'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='38162e2a-3bc2-4c07-80d8-fa445cdc5e8d'
                          and r.input_props->>'previousSourceCommit'='1766ff8391b81c928acae0578cfebcae73d7a1b1'
                          and r.input_props->>'previousFrameCount'='2573'
                          and r.input_props->>'previousLastEncodedFrame'='2572'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT06'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'previousShot05Props')='object'
                          and r.input_props->'previousShot05Props'->>'shotKey'='SHOT05'
                          and r.input_props->'previousShot05Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT05'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT07'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='2b68bda7-8f0d-471f-a2d5-78e5765ac63e'
                          and r.input_props->>'previousSourceCommit'='cf0945e58f4e420c744d0006b665d9bc7edff97d'
                          and r.input_props->>'previousFrameCount'='2373'
                          and r.input_props->>'previousLastEncodedFrame'='2372'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT07'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot06Props')='object'
                          and r.input_props->'previousShot06Props'->>'shotKey'='SHOT06'
                          and r.input_props->'previousShot06Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT06'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT08'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c51cbbda-f832-4c46-8a37-cc3116f50e1f'
                          and r.input_props->>'previousSourceCommit'='232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56'
                          and r.input_props->>'previousFrameCount'='2606'
                          and r.input_props->>'previousLastEncodedFrame'='2605'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT08'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot07Props')='object'
                          and r.input_props->'previousShot07Props'->>'shotKey'='SHOT07'
                          and r.input_props->'previousShot07Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT07'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT09'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a6625262-8567-4d14-993e-6d83816b2272'
                          and r.input_props->>'previousSourceCommit'='702da20aeaac0b60b12048395d61287d57796bda'
                          and r.input_props->>'previousFrameCount'='2719'
                          and r.input_props->>'previousLastEncodedFrame'='2718'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT09'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=11
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot08Props')='object'
                          and r.input_props->'previousShot08Props'->>'shotKey'='SHOT08'
                          and r.input_props->'previousShot08Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT08'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT10'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='e9a8aa58-61e3-4739-a4c1-32efd13d5426'
                          and r.input_props->>'previousSourceCommit'='85efc3127dc9e40accbee0bea44e9309395e64bb'
                          and r.input_props->>'previousFrameCount'='2457'
                          and r.input_props->>'previousLastEncodedFrame'='2456'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT10'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot09Props')='object'
                          and r.input_props->'previousShot09Props'->>'shotKey'='SHOT09'
                          and r.input_props->'previousShot09Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT09'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT11'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='bc8ff415-a943-447c-a883-25751462d8a9'
                          and r.input_props->>'previousSourceCommit'='636e13f05dd26184c88ad13e15e827aa3dc31aff'
                          and r.input_props->>'previousFrameCount'='2059'
                          and r.input_props->>'previousLastEncodedFrame'='2058'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT11'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot10Props')='object'
                          and r.input_props->'previousShot10Props'->>'shotKey'='SHOT10'
                          and r.input_props->'previousShot10Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT10'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT12'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a20700eb-ed28-4136-a26c-d25554e53cd5'
                          and r.input_props->>'previousSourceCommit'='61bc9e27b686201fdd8102b009d7cc33ed89ef16'
                          and r.input_props->>'previousFrameCount'='2637'
                          and r.input_props->>'previousLastEncodedFrame'='2636'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT12'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot11Props')='object'
                          and r.input_props->'previousShot11Props'->>'shotKey'='SHOT11'
                          and r.input_props->'previousShot11Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT11'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT13'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='9728581f-632b-421f-b004-f96281b00569'
                          and r.input_props->>'previousSourceCommit'='00d06593da7c6d8893618f2d90daaba0a3de725f'
                          and r.input_props->>'previousFrameCount'='2613'
                          and r.input_props->>'previousLastEncodedFrame'='2612'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT13'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=5
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot12Props')='object'
                          and r.input_props->'previousShot12Props'->>'shotKey'='SHOT12'
                          and r.input_props->'previousShot12Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT12'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT14'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c9eb0abc-ef56-42c7-8733-b47be4122384'
                          and r.input_props->>'previousSourceCommit'='c97825b00ccdfec07a41737999def2e4c87feb24'
                          and r.input_props->>'previousFrameCount'='2078'
                          and r.input_props->>'previousLastEncodedFrame'='2077'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT14'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=9
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot13Props')='object'
                          and r.input_props->'previousShot13Props'->>'shotKey'='SHOT13'
                          and r.input_props->'previousShot13Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT13'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT15'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='404832c1-0b7d-4de7-a95b-1971445d9a4d'
                          and r.input_props->>'previousSourceCommit'='e1158d874c63205bffb55e4ea6e0e011e667ea75'
                          and r.input_props->>'previousFrameCount'='2018'
                          and r.input_props->>'previousLastEncodedFrame'='2017'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT15'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot14Props')='object'
                          and r.input_props->'previousShot14Props'->>'shotKey'='SHOT14'
                          and r.input_props->'previousShot14Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT14'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                )
                """)
                .param("render",renderId).param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim()).param("sourceSha",sourceSha)
                .query(Boolean.class).single());
    }

    private boolean isVerifiedFactoryWorkerContinuation(HttpServletRequest request) {
        if (jdbc == null) return false;
        java.util.regex.Matcher callback = FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if (!callback.matches()) return false;
        String operation = callback.group(2);
        if (!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
                || ("fail".equals(operation) && "POST".equals(request.getMethod())))) return false;
        if (request.getHeader("X-MediaOS-Episode-Id") != null) return false;
        String worker = request.getHeader("X-Media-OS-Worker");
        if (worker == null || worker.isBlank()) return false;
        UUID render = UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1
                    from remotion_render r
                    join episode_factory_production_run run
                      on run.id::text = r.input_props->>'runId'
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.composition_id in ('AT-FACTORY-SHOT',
                             'AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                      and run.verified_pr_commit=r.input_props->>'expectedSourceCommit'
                      and run.verified_source_digest=r.input_props->>'sourceDigest'
                      and (
                          (r.composition_id='AT-FACTORY-SHOT' and exists(
                              select 1 from episode_factory_shot shot
                              where shot.run_id=run.id
                                and shot.last_requested_render=r.id
                                and shot.shot_key=r.input_props->>'shotKey'
                                and shot.selected_take_id::text=r.input_props->>'voiceTakeId'
                          ))
                          or (r.composition_id in ('AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                              and exists(
                                  select 1 from episode_factory_output_plan output
                                  where output.run_id=run.id and output.render_id=r.id
                                    and output.kind=case
                                        when r.composition_id='AT-FACTORY-MASTER'
                                          then 'MASTER' else 'SHORT' end
                              ))
                      )
                )
                """)
                .param("render",render)
                .param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim())
                .query(Boolean.class).single());
    }

    private String apiPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = request.getContextPath();
        return prefix != null && !prefix.isEmpty() && uri.startsWith(prefix)
                ? uri.substring(prefix.length()) : uri;
    }

    private UUID episodeFor(HttpServletRequest request) {
        String path = apiPath(request);
        String raw = request.getHeader("X-MediaOS-Episode-Id");
        UUID headerId = null;
        if (raw != null && !raw.isBlank()) {
            try {
                headerId = UUID.fromString(raw.trim());
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID.");
            }
        }

        // Worker final callbacks must use their persisted render's episode, not the
        // old single-episode fallback. A forged episode header cannot override it.
        java.util.regex.Matcher finalCpu = FINAL_REMOTION_CALLBACK.matcher(path);
        if (finalCpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Worker render episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(finalCpu.group(1));
            UUID episodeId = jdbc.sql("""
                    select episode_id from remotion_render
                    where id=:render and project_id=:project
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(UUID.class)
                    .optional()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "Remotion worker callback requires a stored episode-scoped render."));
            if (headerId != null && !headerId.equals(episodeId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Worker render episode and header disagree.");
            }
            return episodeId;
        }

        java.util.regex.Matcher splineGpu = LEGACY_SPLINE_GPU_CALLBACK.matcher(path);
        if (splineGpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Spline GPU episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(splineGpu.group(1));
            boolean legacyShot = jdbc.sql("""
                    select exists (
                      select 1 from spline_shot_render r
                      join production_job p on p.id=r.shot_id and p.project_id=r.project_id
                      where r.id=:render and r.project_id=:project
                        and p.task_type='CREATE_RUNTIME_SHOT_V1'
                    )
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(Boolean.class).single();
            if (!legacyShot) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Spline GPU callback is not linked to a verified legacy EP001 render.");
            }
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy Spline GPU callback cannot target another episode.");
            }
            return ProductionOverviewService.EPISODE_ID;
        }

        // New episode workspace URLs are the source of identity. Never trust a
        // conflicting header and never let a missing header fall back to EP001.
        java.util.regex.Matcher match = java.util.regex.Pattern
                .compile("^/api/v1/episodes/([^/]+)(?:/.*)?$")
                .matcher(path);
        if (match.matches()) {
            UUID pathId;
            try {
                pathId = UUID.fromString(match.group(1));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID in URL.");
            }
            if (headerId != null && !headerId.equals(pathId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode ID header and URL disagree.");
            }
            return pathId;
        }

        // Creating a new episode is a project-level creation event. EP001 is
        // only the audit anchor; the new episode is not present in the DB yet.
        if (path.equals("/api/v1/episodes")
                || path.startsWith("/api/v1/episode-packages/")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode catalog creation is project-scoped.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // EP002 fixed-source creative feedback is a project-scoped Director review,
        // not an EP001 episode edit. The existing project audit anchor is used
        // only for global production-memory preflight; the stored feedback remains EP002.
        if (path.matches("^/api/v1/verification/runs/[0-9a-fA-F-]{36}/cancel$")
                || path.equals("/api/v1/verification/automation/arm")
                || path.equals("/api/v1/verification/automation/pause")
                || path.equals("/api/v1/verification/runs")
                || path.matches("^/api/v1/creative/episodes/EP002/voice-cue-review/SHOT(0[1-9]|1[01])$")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT02/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT03/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT04/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT05/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT06/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT07/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT08/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT09/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT10/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/master/render")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT11/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/visual-feedback")
                || path.equals("/api/v1/creative/episodes/EP002/visual-approvals")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/arm")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/pause")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/resume")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "EP002 creative feedback uses the project audit identity, not another episode UUID.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // Legacy routes still write EP001. Explicitly deny alternate IDs.
        if (headerId != null) {
            if (!ProductionOverviewService.EPISODE_ID.equals(headerId))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy route targets EP001; refusing cross-episode write.");
            return headerId;
        }
        if (!memory.hasSingleEpisode()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ambiguous episode routing. Explicit EP001 identity is required for legacy writes.");
        }
        return ProductionOverviewService.EPISODE_ID;
    }

    static String scopeFor(String path) {
        if (path.matches("^/api/v1/episodes/[^/]+/stages/(script|scene|research|voice|visual)(?:/.*)?$")) return "ALL";
        if (path.startsWith("/api/v1/voice") || path.startsWith("/api/v1/studio")) return "VOICE";
        if (path.startsWith("/api/v1/visual") || path.startsWith("/api/v1/remotion")
                || path.startsWith("/api/v1/spline") || path.startsWith("/api/v1/director-visual")) return "VISUAL";
        if (path.startsWith("/api/v1/creative/script") || path.startsWith("/api/v1/production-contract")
                || path.startsWith("/api/v1/locked-script") || path.startsWith("/api/v1/director-script")) return "SCRIPT";
        return "ALL";
    }

    private void reject(HttpServletResponse response, int status, String code, String detail) throws IOException {
        if (response.isCommitted()) return;
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), Map.of(
                "error", code,
                "message", detail == null ? "Creation context check failed." : detail,
                "passed", false
        ));
    }
}

                      and r.input_props->>'narrationSha256'='9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP0072' and p.source_sha256='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).param("failureCallback","fail".equals(operation)).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT01-RSA-TRUST-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='83b9d324e2c90f45021dc75901405653382f46fc075053d131eb37e6ae596622'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot02WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT02'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='2f63594b16b2f4b2622c240d70240aa472d03e9ae09dd0581ded2568fd598184'
                     and r.input_props->>'previousRenderId'='5938d36f-14c2-4baa-af4b-9127a9ddab14'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot03WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT03-PUBLIC-KEY-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT03'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='a6ca4c7f70799b04f101cd9518f7affd9b51e6b6a6b09cd2951635481893d068'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='c75e250899ecf8d6963bada1ea57a972d6b4ced5'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp007Shot04WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT04-RSA-MATH-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT04'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='c40a07df43a6d5c4dd27c3c070c961c3c67a0bc81d093ce77ecec499ef3a6c86'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='fd23437de4d2c0acaf7823c0062ee03f1ceb0f22'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }


    private boolean isVerifiedEp007Shot05WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT05-RSA-SCALE-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT05'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='82d486de6defb103ec16a02f24eff005a549a31be1e6119264ce280c15453303'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='bfefc24ac2831558f87392a5fb5f33345ca7b1ea'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }



    private boolean isVerifiedEp007Shot06WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP007-SHOT06-AUTHENTICATION-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP007' and r.input_props->>'shotKey'='SHOT06'
                     and r.input_props->>'audioSha256' ~ '^[a-f0-9]{64}$'
                      and r.input_props->>'narrationSha256'='5b855a17bef6f26834f4a0fdd2a47bbb68f57af59bdd4dc3b56d58549dd343da'
                     and r.input_props->>'previousRenderId' ~ '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$'
                     and r.input_props->>'previousSourceCommit'='b20d9386b269049c673ac2051236d3ccc13f55f8'
                     and r.input_props->>'previousVideoSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP007' and p.source_sha256='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }




    private boolean isVerifiedEp005WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(select 1 from remotion_render r
                   where r.id=:render and r.project_id=:project and r.episode_id is null
                     and r.composition_id='EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'
                     and r.profile='REVIEW' and r.width=1920 and r.height=1080 and r.fps=30
                     and r.duration_in_frames between 600 and 9000
                     and r.status='RUNNING' and r.worker_id=:worker
                     and r.input_props->>'expectedSourceCommit'=:sourceSha
                     and r.input_props->>'sourceSha256'='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'
                     and r.input_props->>'directorCpuApproved'='true' and r.input_props->>'previewOnly'='false'
                     and r.input_props->>'episodeKey'='EP005' and r.input_props->>'shotKey'='SHOT01'
                     and r.input_props->>'assetSha256' ~ '^[a-f0-9]{64}$'
                     and r.input_props->>'voiceTakeId' is not null and r.input_props->>'renderRequestId' is not null
                     and exists(select 1 from episode_package_import p where p.id::text=r.input_props->>'packageId'
                         and p.episode_key='EP005' and p.source_sha256='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f'))
                """).param("render",renderId).param("project",RENDER_PROJECT_ID)
                  .param("worker",worker.trim()).param("sourceSha",sourceSha).query(Boolean.class).single());
    }

    private boolean isVerifiedEp004WorkerContinuation(HttpServletRequest request) {
        if(jdbc==null)return false;
        java.util.regex.Matcher callback=FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if(!callback.matches())return false;
        String operation=callback.group(2);
        if(!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
              || ("fail".equals(operation) && "POST".equals(request.getMethod()))))
            return false;
        if(request.getHeader("X-MediaOS-Episode-Id")!=null)return false;
        String worker=request.getHeader("X-Media-OS-Worker");
        String sourceSha=request.getHeader("X-Media-OS-Worker-Source-Sha");
        if(worker==null||worker.isBlank()||sourceSha==null
                ||!sourceSha.matches("[a-f0-9]{40}"))return false;
        UUID renderId=UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1 from remotion_render r
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.composition_id in ('EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL',
                                               'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL',
                                               'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL',
                                               'EP004-SHOT06-SERVER-FLEET-V1-VISUAL',
                                               'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL',
                                               'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL',
                                               'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL',
                                                'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL',
                                                 'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL',
                                                 'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL',
                                                 'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL',
                                                 'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL',
                                                 'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL')
                      and r.profile='REVIEW' and r.width=1920 and r.height=1080
                      and r.fps=30 and r.duration_in_frames between 600 and 9000
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.input_props->>'expectedSourceCommit'=:sourceSha
                      and r.input_props->>'sourceSha256'
                          ='a47b5d2af200014828089bcfb0812017970a8ecfe623cefc67456359af4fe365'
                      and r.input_props->>'directorCpuApproved'='true'
                      and r.input_props->>'previewOnly'='false'
                      and r.input_props->>'voiceTakeId' is not null
                      and r.input_props->>'packageId' is not null
                      and r.input_props->>'renderRequestId' is not null
                      and (r.composition_id<>'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT02'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT03'
                          and r.input_props->>'previousRenderId'='20758da0-46f9-4973-9ef8-ec93eb437a5a'
                          and r.input_props->>'previousSourceCommit'='714d7c31affb84793780eee42bc5062387b069a7'
                          and r.input_props->>'previousFrameCount'='2124'
                          and r.input_props->>'previousLastEncodedFrame'='2123'
                          and r.input_props->>'worldStartFrame'='4123'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'previousShot02Props')='object'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40))
                      and (r.composition_id<>'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                        or (r.input_props->>'shotKey'='SHOT04'
                          and r.input_props->>'breathFrames'='72'
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and exists(select 1 from episode_director_shot_lock previousLock
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT03'
                              and previousLock.render_id::text=
                                  r.input_props->>'previousRenderId')))
                      and (r.composition_id<>'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT05'
                          and r.input_props->>'breathFrames'='72'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues') between 2 and 40
                          and jsonb_typeof(r.input_props->'previousShot04Props')='object'
                          and r.input_props->'previousShot04Props'->>'shotKey'='SHOT04'
                          and r.input_props->'previousShot04Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT04'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT06'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='38162e2a-3bc2-4c07-80d8-fa445cdc5e8d'
                          and r.input_props->>'previousSourceCommit'='1766ff8391b81c928acae0578cfebcae73d7a1b1'
                          and r.input_props->>'previousFrameCount'='2573'
                          and r.input_props->>'previousLastEncodedFrame'='2572'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT06'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'previousShot05Props')='object'
                          and r.input_props->'previousShot05Props'->>'shotKey'='SHOT05'
                          and r.input_props->'previousShot05Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT05'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT07'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='2b68bda7-8f0d-471f-a2d5-78e5765ac63e'
                          and r.input_props->>'previousSourceCommit'='cf0945e58f4e420c744d0006b665d9bc7edff97d'
                          and r.input_props->>'previousFrameCount'='2373'
                          and r.input_props->>'previousLastEncodedFrame'='2372'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT07'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot06Props')='object'
                          and r.input_props->'previousShot06Props'->>'shotKey'='SHOT06'
                          and r.input_props->'previousShot06Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT06'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT06-SERVER-FLEET-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT08'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c51cbbda-f832-4c46-8a37-cc3116f50e1f'
                          and r.input_props->>'previousSourceCommit'='232fb7ef9dbcfa2e2d8c3d9e326660ea2a17be56'
                          and r.input_props->>'previousFrameCount'='2606'
                          and r.input_props->>'previousLastEncodedFrame'='2605'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT08'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot07Props')='object'
                          and r.input_props->'previousShot07Props'->>'shotKey'='SHOT07'
                          and r.input_props->'previousShot07Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT07'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT09'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a6625262-8567-4d14-993e-6d83816b2272'
                          and r.input_props->>'previousSourceCommit'='702da20aeaac0b60b12048395d61287d57796bda'
                          and r.input_props->>'previousFrameCount'='2719'
                          and r.input_props->>'previousLastEncodedFrame'='2718'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT09'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=11
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot08Props')='object'
                          and r.input_props->'previousShot08Props'->>'shotKey'='SHOT08'
                          and r.input_props->'previousShot08Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT08'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                      and (r.composition_id<>'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT10'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='e9a8aa58-61e3-4739-a4c1-32efd13d5426'
                          and r.input_props->>'previousSourceCommit'='85efc3127dc9e40accbee0bea44e9309395e64bb'
                          and r.input_props->>'previousFrameCount'='2457'
                          and r.input_props->>'previousLastEncodedFrame'='2456'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT10'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot09Props')='object'
                          and r.input_props->'previousShot09Props'->>'shotKey'='SHOT09'
                          and r.input_props->'previousShot09Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT09'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT11'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='bc8ff415-a943-447c-a883-25751462d8a9'
                          and r.input_props->>'previousSourceCommit'='636e13f05dd26184c88ad13e15e827aa3dc31aff'
                          and r.input_props->>'previousFrameCount'='2059'
                          and r.input_props->>'previousLastEncodedFrame'='2058'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT11'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=8
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot10Props')='object'
                          and r.input_props->'previousShot10Props'->>'shotKey'='SHOT10'
                          and r.input_props->'previousShot10Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT10'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT12'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='a20700eb-ed28-4136-a26c-d25554e53cd5'
                          and r.input_props->>'previousSourceCommit'='61bc9e27b686201fdd8102b009d7cc33ed89ef16'
                          and r.input_props->>'previousFrameCount'='2637'
                          and r.input_props->>'previousLastEncodedFrame'='2636'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT12'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=10
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot11Props')='object'
                          and r.input_props->'previousShot11Props'->>'shotKey'='SHOT11'
                          and r.input_props->'previousShot11Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT11'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT13'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='9728581f-632b-421f-b004-f96281b00569'
                          and r.input_props->>'previousSourceCommit'='00d06593da7c6d8893618f2d90daaba0a3de725f'
                          and r.input_props->>'previousFrameCount'='2613'
                          and r.input_props->>'previousLastEncodedFrame'='2612'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT13'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=5
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot12Props')='object'
                          and r.input_props->'previousShot12Props'->>'shotKey'='SHOT12'
                          and r.input_props->'previousShot12Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT12'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT14'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='c9eb0abc-ef56-42c7-8733-b47be4122384'
                          and r.input_props->>'previousSourceCommit'='c97825b00ccdfec07a41737999def2e4c87feb24'
                          and r.input_props->>'previousFrameCount'='2078'
                          and r.input_props->>'previousLastEncodedFrame'='2077'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT14'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=9
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot13Props')='object'
                          and r.input_props->'previousShot13Props'->>'shotKey'='SHOT13'
                          and r.input_props->'previousShot13Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT13'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                       and (r.composition_id<>'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL'
                        or (r.input_props->>'episodeKey'='EP004'
                          and r.input_props->>'shotKey'='SHOT15'
                          and r.input_props->>'breathFrames'='72'
                          and r.input_props->>'previousRenderId'='404832c1-0b7d-4de7-a95b-1971445d9a4d'
                          and r.input_props->>'previousSourceCommit'='e1158d874c63205bffb55e4ea6e0e011e667ea75'
                          and r.input_props->>'previousFrameCount'='2018'
                          and r.input_props->>'previousLastEncodedFrame'='2017'
                          and length(r.input_props->>'previousVideoSha256')=64
                          and length(r.input_props->>'voiceAudioSha256')=64
                          and exists(select 1 from episode_package_shot s
                            join episode_package_voice_take t on t.shot_id=s.id
                            join episode_package_voice_choice ch on ch.shot_id=s.id and ch.take_id=t.id and ch.revision=t.revision
                            where s.package_id=(r.input_props->>'packageId')::uuid and s.shot_key='SHOT15'
                              and t.id::text=r.input_props->>'voiceTakeId' and t.revision::text=r.input_props->>'scriptRevision'
                              and t.audio_sha256=r.input_props->>'voiceAudioSha256'
                              and t.storage_status='OBJECT_VERIFIED'
                              and t.generated_alignment->>'mediaos_spoken_script_sha256'=r.input_props->>'narrationSha256'
                              and t.revision=(select max(revision) from episode_package_shot_revision where shot_id=s.id)
                              and ch.id=(select newest.id from episode_package_voice_choice newest where newest.shot_id=s.id and newest.revision=t.revision order by newest.selected_at desc,newest.id desc limit 1))
                          and jsonb_typeof(r.input_props->'verifiedCues')='array'
                          and jsonb_array_length(r.input_props->'verifiedCues')=6
                          and jsonb_typeof(r.input_props->'eventFrames')='object'
                          and jsonb_typeof(r.input_props->'previousShot14Props')='object'
                          and r.input_props->'previousShot14Props'->>'shotKey'='SHOT14'
                          and r.input_props->'previousShot14Props'->>'expectedSourceCommit'=
                              r.input_props->>'previousSourceCommit'
                          and exists(
                            select 1 from episode_director_shot_lock previousLock
                            join remotion_render previous on previous.id=previousLock.render_id
                            where previousLock.package_id=(r.input_props->>'packageId')::uuid
                              and previousLock.shot_key='SHOT14'
                              and previousLock.render_id::text=r.input_props->>'previousRenderId'
                              and previous.composition_id='EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL'
                              and previous.status='SUCCEEDED'
                              and previous.video_sha256=r.input_props->>'previousVideoSha256'
                              and previous.duration_in_frames::text=
                                  r.input_props->>'previousFrameCount'
                              and previous.input_props->>'worldStartFrame'=
                                  r.input_props->>'previousWorldStartFrame')))
                )
                """)
                .param("render",renderId).param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim()).param("sourceSha",sourceSha)
                .query(Boolean.class).single());
    }

    private boolean isVerifiedFactoryWorkerContinuation(HttpServletRequest request) {
        if (jdbc == null) return false;
        java.util.regex.Matcher callback = FINAL_REMOTION_CALLBACK.matcher(apiPath(request));
        if (!callback.matches()) return false;
        String operation = callback.group(2);
        if (!(("complete".equals(operation) && "PUT".equals(request.getMethod()))
                || ("fail".equals(operation) && "POST".equals(request.getMethod())))) return false;
        if (request.getHeader("X-MediaOS-Episode-Id") != null) return false;
        String worker = request.getHeader("X-Media-OS-Worker");
        if (worker == null || worker.isBlank()) return false;
        UUID render = UUID.fromString(callback.group(1));
        return Boolean.TRUE.equals(jdbc.sql("""
                select exists(
                    select 1
                    from remotion_render r
                    join episode_factory_production_run run
                      on run.id::text = r.input_props->>'runId'
                    where r.id=:render and r.project_id=:project
                      and r.episode_id is null
                      and r.status='RUNNING' and r.worker_id=:worker
                      and r.composition_id in ('AT-FACTORY-SHOT',
                             'AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                      and run.verified_pr_commit=r.input_props->>'expectedSourceCommit'
                      and run.verified_source_digest=r.input_props->>'sourceDigest'
                      and (
                          (r.composition_id='AT-FACTORY-SHOT' and exists(
                              select 1 from episode_factory_shot shot
                              where shot.run_id=run.id
                                and shot.last_requested_render=r.id
                                and shot.shot_key=r.input_props->>'shotKey'
                                and shot.selected_take_id::text=r.input_props->>'voiceTakeId'
                          ))
                          or (r.composition_id in ('AT-FACTORY-MASTER','AT-FACTORY-SHORT')
                              and exists(
                                  select 1 from episode_factory_output_plan output
                                  where output.run_id=run.id and output.render_id=r.id
                                    and output.kind=case
                                        when r.composition_id='AT-FACTORY-MASTER'
                                          then 'MASTER' else 'SHORT' end
                              ))
                      )
                )
                """)
                .param("render",render)
                .param("project",RENDER_PROJECT_ID)
                .param("worker",worker.trim())
                .query(Boolean.class).single());
    }

    private String apiPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = request.getContextPath();
        return prefix != null && !prefix.isEmpty() && uri.startsWith(prefix)
                ? uri.substring(prefix.length()) : uri;
    }

    private UUID episodeFor(HttpServletRequest request) {
        String path = apiPath(request);
        String raw = request.getHeader("X-MediaOS-Episode-Id");
        UUID headerId = null;
        if (raw != null && !raw.isBlank()) {
            try {
                headerId = UUID.fromString(raw.trim());
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID.");
            }
        }

        // Worker final callbacks must use their persisted render's episode, not the
        // old single-episode fallback. A forged episode header cannot override it.
        java.util.regex.Matcher finalCpu = FINAL_REMOTION_CALLBACK.matcher(path);
        if (finalCpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Worker render episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(finalCpu.group(1));
            UUID episodeId = jdbc.sql("""
                    select episode_id from remotion_render
                    where id=:render and project_id=:project
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(UUID.class)
                    .optional()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "Remotion worker callback requires a stored episode-scoped render."));
            if (headerId != null && !headerId.equals(episodeId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Worker render episode and header disagree.");
            }
            return episodeId;
        }

        java.util.regex.Matcher splineGpu = LEGACY_SPLINE_GPU_CALLBACK.matcher(path);
        if (splineGpu.matches()) {
            if (jdbc == null) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Spline GPU episode lookup is unavailable.");
            }
            UUID renderId = UUID.fromString(splineGpu.group(1));
            boolean legacyShot = jdbc.sql("""
                    select exists (
                      select 1 from spline_shot_render r
                      join production_job p on p.id=r.shot_id and p.project_id=r.project_id
                      where r.id=:render and r.project_id=:project
                        and p.task_type='CREATE_RUNTIME_SHOT_V1'
                    )
                    """)
                    .param("render", renderId)
                    .param("project", RENDER_PROJECT_ID)
                    .query(Boolean.class).single();
            if (!legacyShot) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Spline GPU callback is not linked to a verified legacy EP001 render.");
            }
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy Spline GPU callback cannot target another episode.");
            }
            return ProductionOverviewService.EPISODE_ID;
        }

        // New episode workspace URLs are the source of identity. Never trust a
        // conflicting header and never let a missing header fall back to EP001.
        java.util.regex.Matcher match = java.util.regex.Pattern
                .compile("^/api/v1/episodes/([^/]+)(?:/.*)?$")
                .matcher(path);
        if (match.matches()) {
            UUID pathId;
            try {
                pathId = UUID.fromString(match.group(1));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid episode ID in URL.");
            }
            if (headerId != null && !headerId.equals(pathId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode ID header and URL disagree.");
            }
            return pathId;
        }

        // Creating a new episode is a project-level creation event. EP001 is
        // only the audit anchor; the new episode is not present in the DB yet.
        if (path.equals("/api/v1/episodes")
                || path.startsWith("/api/v1/episode-packages/")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Episode catalog creation is project-scoped.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // EP002 fixed-source creative feedback is a project-scoped Director review,
        // not an EP001 episode edit. The existing project audit anchor is used
        // only for global production-memory preflight; the stored feedback remains EP002.
        if (path.matches("^/api/v1/verification/runs/[0-9a-fA-F-]{36}/cancel$")
                || path.equals("/api/v1/verification/automation/arm")
                || path.equals("/api/v1/verification/automation/pause")
                || path.equals("/api/v1/verification/runs")
                || path.matches("^/api/v1/creative/episodes/EP002/voice-cue-review/SHOT(0[1-9]|1[01])$")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT02/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT03/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT04/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT05/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT06/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT07/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT08/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT09/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT10/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/master/render")
                || path.equals("/api/v1/creative/episodes/EP002/shots/SHOT11/render-preview")
                || path.equals("/api/v1/creative/episodes/EP002/visual-feedback")
                || path.equals("/api/v1/creative/episodes/EP002/visual-approvals")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/arm")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/pause")
                || path.equals("/api/v1/creative/episodes/EP002/codex-automation/resume")) {
            if (headerId != null && !headerId.equals(ProductionOverviewService.EPISODE_ID))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "EP002 creative feedback uses the project audit identity, not another episode UUID.");
            return ProductionOverviewService.EPISODE_ID;
        }

        // Legacy routes still write EP001. Explicitly deny alternate IDs.
        if (headerId != null) {
            if (!ProductionOverviewService.EPISODE_ID.equals(headerId))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Legacy route targets EP001; refusing cross-episode write.");
            return headerId;
        }
        if (!memory.hasSingleEpisode()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ambiguous episode routing. Explicit EP001 identity is required for legacy writes.");
        }
        return ProductionOverviewService.EPISODE_ID;
    }

    static String scopeFor(String path) {
        if (path.matches("^/api/v1/episodes/[^/]+/stages/(script|scene|research|voice|visual)(?:/.*)?$")) return "ALL";
        if (path.startsWith("/api/v1/voice") || path.startsWith("/api/v1/studio")) return "VOICE";
        if (path.startsWith("/api/v1/visual") || path.startsWith("/api/v1/remotion")
                || path.startsWith("/api/v1/spline") || path.startsWith("/api/v1/director-visual")) return "VISUAL";
        if (path.startsWith("/api/v1/creative/script") || path.startsWith("/api/v1/production-contract")
                || path.startsWith("/api/v1/locked-script") || path.startsWith("/api/v1/director-script")) return "SCRIPT";
        return "ALL";
    }

    private void reject(HttpServletResponse response, int status, String code, String detail) throws IOException {
        if (response.isCommitted()) return;
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), Map.of(
                "error", code,
                "message", detail == null ? "Creation context check failed." : detail,
                "passed", false
        ));
    }
}
