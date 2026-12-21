package com.architecturalthinking.mediaos.workflow;

import com.architecturalthinking.mediaos.remotion.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://127\\.0\\.0\\.1:55449/mediaos_unified_ci")
class RevisionVideoStoragePostgresTest {
    @Test void ownerQueuesWorkerCompletesPrivateArtifactAndLocksExactRevision() throws Exception {
        var ds=new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"),"media_os","media_os");
        var jdbc=JdbcClient.create(ds);
        var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        var mapper=new ObjectMapper();
        var workspaces=mock(EpisodeWorkspaceService.class);
        var revisions=mock(ShotRevisionService.class);
        var storage=mock(StorageHealthService.class);
        var objects=mock(MediaObjectStore.class);
        when(objects.writable()).thenReturn(true);
        when(workspaces.writesEnabled()).thenReturn(true);
        UUID ep=UUID.randomUUID(), voice=UUID.randomUUID();
        String source="a".repeat(40), worker="local-test-"+ep, shot="SHOT 01";
        String issuer="https://ci.example.invalid", subject="owner-"+ep;
        authenticate(issuer,subject);
        var approved=Files.readAllBytes(Path.of(System.getenv("EXEC006_MP4_FIXTURE")));
        var sha=FactoryShotSceneCompiler.sha256(approved);
        var input=new LinkedHashMap<String,Object>(Map.of("shotKey","SHOT01","workspaceShotKey",shot,"shotRevision",1,
                "scriptRevision",1,"voiceTakeId",voice,"expectedSourceCommit",source,"durationInFrames",36));
        var intake=spy(new EpisodeRevisionVideoController(jdbc,mapper,workspaces,revisions,objects,storage,true,source));
        doAnswer(i->new LinkedHashMap<>(input)).when(intake).approvedInputs(ep,"EP996",shot,1,source);
        var review=new EpisodeRevisionVideoReviewController(intake,revisions,jdbc,mapper,objects);
        var cpu=new RemotionCpuWorkerController(jdbc,mapper,storage,"fixture-key",null,objects);
        var playback=new RemotionRenderController(jdbc,mapper,null,storage,objects);
        try {
            jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:p,'EP996','Local storage proof','VISUAL','DRAFT')")
                    .param("id",ep).param("p",ProductionOverviewService.PROJECT_ID).update();
            jdbc.sql("insert into episode_workspace_event(id,episode_id,event_type,note,actor_issuer,actor_subject) values(gen_random_uuid(),:ep,'EPISODE_CREATED','fixture',:issuer,:subject)")
                    .param("ep",ep).param("issuer",issuer).param("subject",subject).update();
            jdbc.sql("insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,narration) values(gen_random_uuid(),:ep,:shot,1,1,'LOCKED','fixture')")
                    .param("ep",ep).param("shot",shot).update();
            RevisionVoiceFixture.insert(jdbc,ep,"EP996",shot,voice,true);
            jdbc.sql("insert into episode_factory_worker_capability(worker_id,source_commit,bundled_scenes,build_checked) values(:worker,:source,'[]',true)")
                    .param("worker",worker).param("source",source).update();
            var request=new EpisodeRevisionVideoController.Request(1,"DIRECTOR_APPROVE_VIDEO_RENDER","synthetic local approval",null);
            var selected=new EpisodeRevisionVideoController.Request(1,request.decision(),request.directorNote(),null,UUID.randomUUID(),source);
            var wrong=new EpisodeRevisionVideoController.Request(1,request.decision(),request.directorNote(),null,null,"b".repeat(40));
            assertThrows(ResponseStatusException.class,()->tx.execute(s->intake.queue(ep,shot,selected)));
            assertThrows(ResponseStatusException.class,()->tx.execute(s->intake.queue(ep,shot,wrong)));
            jdbc.sql("update episode_factory_worker_capability set last_heartbeat_at=now()-interval '121 seconds' where worker_id=:worker")
                    .param("worker",worker).update();
            assertEquals(false,intake.history(ep,shot).get("workerReady"));
            assertThrows(ResponseStatusException.class,()->tx.execute(s->intake.queue(ep,shot,request)));
            jdbc.sql("update episode_factory_worker_capability set last_heartbeat_at=now() where worker_id=:worker")
                    .param("worker",worker).update();
            assertEquals(true,intake.history(ep,shot).get("workerReady"));
            var queued=tx.execute(s->intake.queue(ep,shot,request));
            UUID id=(UUID)queued.get("renderId");
            assertEquals(id,tx.execute(s->intake.queue(ep,shot,request)).get("renderId"));
            assertNull(tx.execute(s->cpu.claim("fixture-key",worker,"b".repeat(40),"AT-FACTORY-REVISION-SHOT")).getBody());
            assertEquals(id,tx.execute(s->cpu.claim("fixture-key",worker,source,"AT-FACTORY-REVISION-SHOT")).getBody().get("renderId"));
            String objectKey="mediaos/media/video/v1/"+id+".mp4";
            when(objects.uploadVideoVerified(id,approved)).thenReturn(new MediaObjectStore.Stored(objectKey,sha,approved.length));
            tx.execute(s->cpu.complete(id,"fixture-key",worker,approved));
            assertTrue(jdbc.sql("select video_data is null and video_object_key=:key and video_sha256=:sha from remotion_render where id=:id")
                    .param("key",objectKey).param("sha",sha).param("id",id).query(Boolean.class).single());
            when(objects.downloadVideoVerified(objectKey,sha,(long)approved.length)).thenReturn(approved);
            doAnswer(i->{long start=i.getArgument(3),end=i.getArgument(4);java.io.OutputStream out=i.getArgument(5);out.write(approved,(int)start,(int)(end-start+1));return null;})
                    .when(objects).streamVideoRange(eq(objectKey),eq(sha),eq((long)approved.length),anyLong(),anyLong(),any());
            var range=playback.video(id,"bytes=0-31",false);
            assertEquals(206,range.getStatusCode().value());
            var out=new ByteArrayOutputStream();range.getBody().writeTo(out);
            assertArrayEquals(Arrays.copyOfRange(approved,0,32),out.toByteArray());
            var download=playback.video(id,null,true);out.reset();download.getBody().writeTo(out);
            assertEquals(sha,FactoryShotSceneCompiler.sha256(out.toByteArray()));
            authenticate(issuer,"other");
            assertThrows(ResponseStatusException.class,()->playback.video(id,null,false));
            authenticate(issuer,subject);
            var approval=new EpisodeRevisionVideoReviewController.Approval(1,id,sha,"DIRECTOR_LOCK_VIDEO","synthetic review approval");
            assertEquals(true,tx.execute(s->review.lock(ep,shot,approval)).get("videoLocked"));
            assertEquals(id,jdbc.sql("select render_id from episode_revision_video_lock where episode_id=:ep").param("ep",ep).query(UUID.class).single());
        } finally {
            SecurityContextHolder.clearContext();
            jdbc.sql("delete from episode_factory_worker_capability where worker_id=:worker").param("worker",worker).update();
            for(String table:List.of("episode_revision_video_lock","episode_revision_voice_take","ep002_voice_generation_ledger","episode_shot_revision","episode_workspace_event","remotion_render"))
                jdbc.sql("delete from "+table+" where episode_id=:ep").param("ep",ep).update();
            jdbc.sql("delete from episode where id=:ep").param("ep",ep).update();
        }
    }

    private static void authenticate(String issuer,String subject){
        var jwt=Jwt.withTokenValue("fixture").header("alg","none").issuer(issuer).subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }
}
