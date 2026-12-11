package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/** Called ONLY inside the existing authenticated CPU completion transaction,
 * after the render row has been locked. Does not authorize a claim or a render. */
public final class ScenePlanWorkerReceiptStore {
    private ScenePlanWorkerReceiptStore() {}
    public record Verified(ScenePlanWorkerReceipt.Expected expected,String workerId,String payload,String digest) {}
    private record Row(String composition,String worker,String commit,String wireSha,String planJson,String audioSha,int frames,String measuredSeconds,String scope,String episode,String shot) {}
    public static Verified verifyIfScenePlan(JdbcClient jdbc,ObjectMapper mapper,UUID renderId,String workerId,String header,byte[] video) {
        Row row=jdbc.sql("""
                select composition_id,worker_id,input_props->>'expectedSourceCommit',input_props->>'scenePlanSha256',
                       input_props->>'scenePlanJson',input_props->>'audioSha256',duration_in_frames,input_props->>'measuredSeconds',
                       input_props->>'scope',input_props->>'episodeKey',input_props->>'shotKey'
                  from remotion_render where id=:id and project_id='11111111-1111-1111-1111-111111111111'::uuid
                    and status='RUNNING' and worker_id=:worker for update
                """).param("id",renderId).param("worker",workerId)
                .query((rs,n)->new Row(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6),rs.getInt(7),rs.getString(8),rs.getString(9),rs.getString(10),rs.getString(11)))
                .optional().orElseThrow(()->conflict("RECEIPT_RENDER_NOT_CLAIMED"));
        if(!ScenePlanExecutionContract.COMPOSITION.equals(row.composition())){
            if(header!=null)throw conflict("RECEIPT_WRONG_COMPOSITION");
            return null;
        }
        try {
            if(header==null||header.length()>4096||!header.matches("[A-Za-z0-9_-]+"))throw new IllegalArgumentException("RECEIPT_HEADER_REQUIRED");
            if(row.planJson()==null||row.planJson().getBytes(StandardCharsets.UTF_8).length>64000
                    ||!ScenePlanExecutionContract.digest(row.planJson().getBytes(StandardCharsets.UTF_8)).equals(row.wireSha()))throw new IllegalArgumentException("RECEIPT_PLAN_WIRE_MISMATCH");
            var wirePlan=readWirePlan(mapper,row.planJson().getBytes(StandardCharsets.UTF_8),row.scope(),row.episode(),row.shot());
            if(wirePlan.durationInFrames()!=row.frames())throw new IllegalArgumentException("RECEIPT_PLAN_CLOCK");
            byte[] raw=Base64.getUrlDecoder().decode(header);
            if(!Base64.getUrlEncoder().withoutPadding().encodeToString(raw).equals(header))throw new IllegalArgumentException("RECEIPT_ENCODING");
            var reader=mapper.readerFor(ScenePlanWorkerReceipt.Evidence.class)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            var receipt=(ScenePlanWorkerReceipt.Evidence)reader.readValue(raw);
            var expected=new ScenePlanWorkerReceipt.Expected(renderId,row.commit(),row.wireSha(),row.audioSha(),
                    ScenePlanExecutionContract.digest(video),video.length,row.frames(),new BigDecimal(row.measuredSeconds()));
            ScenePlanWorkerReceipt.verify(expected,receipt);
            return new Verified(expected,row.worker(),new String(raw,StandardCharsets.UTF_8),ScenePlanExecutionContract.digest(raw));
        }catch(Exception invalid){throw conflict("INVALID_SCENE_PLAN_NATIVE_RECEIPT");}
    }
    public static void record(JdbcClient jdbc,Verified verified,MediaObjectStore.Stored uploaded){
        if(verified==null)return;
        var expected=verified.expected();
        if(uploaded==null||!expected.videoSha256().equals(uploaded.sha256())||expected.bytes()!=uploaded.byteCount()
                ||!("mediaos/media/video/v1/"+expected.renderId()+".mp4").equals(uploaded.key()))throw conflict("RECEIPT_UPLOADED_BYTES_MISMATCH");
        int inserted=jdbc.sql("""
                insert into episode_scene_plan_worker_receipt(render_id,worker_id,source_commit,plan_wire_sha256,
                    audio_sha256,video_sha256,receipt_sha256,payload_json)
                values(:render,:worker,:commit,:plan,:audio,:video,:digest,:payload)
                on conflict(render_id) do nothing
                """).param("render",expected.renderId()).param("worker",verified.workerId()).param("commit",expected.sourceCommit())
                .param("plan",expected.planWireSha256()).param("audio",expected.audioSha256()).param("video",expected.videoSha256())
                .param("digest",verified.digest()).param("payload",verified.payload()).update();
        if(inserted!=1)throw conflict("RECEIPT_ALREADY_EXISTS");
    }
    public record Recorded(String planFingerprint,String receiptSha256) {}
    private record Saved(String worker,String renderWorker,String commit,String wireSha,String audioSha,String videoSha,
                         String receiptSha,String payload,String planJson,String measuredSeconds,String scope) {}
    /** Review the exact server-stored completion receipt, not client JSON or a recomputed fiction.
     * The caller separately verifies the current approved voice and original private MP4 bytes. */
    public static Recorded requireRecorded(JdbcClient jdbc,ObjectMapper mapper,ScenePlanDirectorReviewPolicy.Media media) {
        Saved saved=jdbc.sql("""
                select c.worker_id,r.worker_id,c.source_commit,c.plan_wire_sha256,c.audio_sha256,c.video_sha256,
                       c.receipt_sha256,c.payload_json,r.input_props->>'scenePlanJson',r.input_props->>'measuredSeconds',r.input_props->>'scope'
                  from episode_scene_plan_worker_receipt c join remotion_render r on r.id=c.render_id
                 where c.render_id=:render and r.status='SUCCEEDED' and r.composition_id='AT-FACTORY-SCENE-PLAN'
                   and r.project_id='11111111-1111-1111-1111-111111111111'::uuid
                   and ((r.input_props->>'scope'='ADMITTED_SCENE_PLAN_V1' and r.input_props->>'shotKey'='SHOT01')
                     or (r.input_props->>'scope'='ADMITTED_SCENE_PLAN_CONTINUITY_V2' and r.input_props->>'shotKey' ~ '^SHOT(0[2-9]|[1-3][0-9]|40)$'))
                   and r.input_props->>'packageId'=:package and r.input_props->>'episodeKey'=:episode
                   and r.input_props->>'shotKey'=:shot and r.input_props->>'sourceSha256'=:source
                   and r.input_props->>'expectedSourceCommit'=c.source_commit
                   and r.input_props->>'scenePlanSha256'=c.plan_wire_sha256
                   and r.input_props->>'audioSha256'=c.audio_sha256
                   and r.video_sha256=c.video_sha256 and r.video_storage_verified_at is not null
                """).param("render",media.renderId()).param("package",media.packageId().toString()).param("episode",media.episodeKey())
                .param("shot",media.shotKey()).param("source",media.sourceSha256())
                .query((rs,n)->new Saved(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),
                        rs.getString(6),rs.getString(7),rs.getString(8),rs.getString(9),rs.getString(10),rs.getString(11)))
                .optional().orElseThrow(()->conflict("RECORDED_SCENE_PLAN_RECEIPT_REQUIRED"));
        try {
            if(saved.worker()==null||!saved.worker().equals(saved.renderWorker())
                    ||!media.sourceCommit().equals(saved.commit())||!media.audioSha256().equals(saved.audioSha())
                    ||!media.videoSha256().equals(saved.videoSha()))throw new IllegalArgumentException("RECEIPT_MEDIA_IDENTITY");
            byte[] raw=saved.payload().getBytes(StandardCharsets.UTF_8),planBytes=saved.planJson().getBytes(StandardCharsets.UTF_8);
            if(raw.length>3072||planBytes.length>64000||!ScenePlanExecutionContract.digest(raw).equals(saved.receiptSha())
                    ||!ScenePlanExecutionContract.digest(planBytes).equals(saved.wireSha()))throw new IllegalArgumentException("RECEIPT_READBACK_HASH");
            var reader=mapper.readerFor(ScenePlanWorkerReceipt.Evidence.class)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            var receipt=(ScenePlanWorkerReceipt.Evidence)reader.readValue(raw);
            var expected=new ScenePlanWorkerReceipt.Expected(media.renderId(),saved.commit(),saved.wireSha(),saved.audioSha(),
                    media.videoSha256(),media.bytes(),media.frames(),new BigDecimal(saved.measuredSeconds()));
            ScenePlanWorkerReceipt.verify(expected,receipt);
            var plan=readWirePlan(mapper,planBytes,saved.scope(),media.episodeKey(),media.shotKey());
            if(plan.durationInFrames()!=media.frames())throw new IllegalArgumentException("RECEIPT_PLAN_CLOCK");
            return new Recorded(plan.fingerprint(),saved.receiptSha());
        }catch(Exception invalid){throw conflict("RECORDED_SCENE_PLAN_RECEIPT_INVALID");}
    }
    /** The receipt's existing planWireSha256 binds the complete V2 envelope, not
     * merely the current plan. No new mutable receipt field or schema is introduced. */
    private static DeterministicScenePlanner.Plan readWirePlan(ObjectMapper mapper,byte[] bytes,String scope,String episode,String shot)throws java.io.IOException{
        if(!SceneProductionPreflight.eligible(episode))throw new IllegalArgumentException("RECEIPT_PROTECTED_EPISODE");
        if(DeterministicScenePlanner.CONTINUITY_SCOPE.equals(scope)){
            var wire=(DeterministicScenePlanner.ContinuedPlan)mapper.readerFor(DeterministicScenePlanner.ContinuedPlan.class)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readValue(bytes);
            if(wire==null||!episode.equals(wire.episodeKey())||!shot.equals(wire.shotKey()))throw new IllegalArgumentException("RECEIPT_CONTINUITY_SCOPE");
            ScenePlanExecutionContract.verifyContinuedPlan(wire);
            return wire.plan();
        }
        if(!"ADMITTED_SCENE_PLAN_V1".equals(scope)||!"SHOT01".equals(shot))throw new IllegalArgumentException("RECEIPT_WIRE_SCOPE");
        var plan=(DeterministicScenePlanner.Plan)mapper.readerFor(DeterministicScenePlanner.Plan.class)
                .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .with(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readValue(bytes);
        ScenePlanExecutionContract.verifyPlan(plan);return plan;
    }
    private static ResponseStatusException conflict(String reason){return new ResponseStatusException(HttpStatus.CONFLICT,reason);}
}
