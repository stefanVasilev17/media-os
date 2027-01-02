package com.architecturalthinking.mediaos.workflow;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Only files that belong to retired episodes alone are listed or deleted, and only the list the Director saw. */
@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = "jdbc:postgresql://(localhost|127\\.0\\.0\\.1):(5432|55467)/media_os")
class RetiredMediaPostgresTest {
    private static final UUID PROJECT = UUID.fromString("11111111-1111-1111-1111-111111111111"), AUDIT = UUID.randomUUID();
    private static final String ISSUER = "https://retired-media.test", SHA = "c".repeat(64);
    private static final long BYTES = 4096;

    private final DriverManagerDataSource source = new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"), "media_os", "media_os");
    private final JdbcClient jdbc = JdbcClient.create(source);
    private final Map<String, String> bucket = new ConcurrentHashMap<>();
    private final RetiredMediaService media = new RetiredMediaService(jdbc, store());

    @BeforeEach
    void migrate() {
        Flyway.configure().dataSource(source).load().migrate();
        signIn("owner");
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deletesEveryRetiredFileAndNothingElse() {
        rolledBack(() -> {
            UUID retired = episode("EP0072", "owner"), live = episode("EP00722", "owner"), foreign = episode("EP007", "other");
            UUID locked = video(retired), draft = video(retired), liveVideo = video(live), foreignVideo = video(foreign);
            lock(retired, "SHOT01", locked);
            String liveVoice = voice(live, "EP00722"), retiredVoice = voice(retired, "EP0072");
            bucket.put("mediaos/media/video/v1/unrelated.mp4", SHA);

            var list = media.inventory();
            assertEquals(3, list.files());
            assertEquals(3 * BYTES, list.bytes());
            assertEquals(Set.of("EP0072"), new TreeSet<>(list.items().stream().map(RetiredMediaService.Item::episodeKey).toList()));
            assertEquals(1, list.items().stream().filter(RetiredMediaService.Item::locked).count());

            var left = media.delete(new RetiredMediaService.Deletion(true, list.digest()), AUDIT);
            assertEquals(0, left.files());
            assertEquals(Set.of(MediaObjectStore.videoKey(liveVideo), MediaObjectStore.videoKey(foreignVideo), liveVoice,
                    "mediaos/media/video/v1/unrelated.mp4"), bucket.keySet());
            assertFalse(bucket.containsKey(retiredVoice) || bucket.containsKey(MediaObjectStore.videoKey(draft)));
            assertEquals(2, jdbc.sql("select count(*) from remotion_render where id in (:ids) and video_object_key is not null")
                    .param("ids", List.of(locked, draft)).query(Integer.class).single());
        });
    }

    @Test
    void keepsAFileThatALiveEpisodeAlsoUses() {
        rolledBack(() -> {
            UUID shared = video(episode("EP0072", "owner"));
            lock(episode("EP00722", "owner"), "SHOT01", shared);
            assertEquals(0, media.inventory().files());
        });
    }

    @Test
    void refusesWithoutConfirmationOrWithAnOutdatedList() {
        rolledBack(() -> {
            UUID retired = episode("EP006", "owner");
            video(retired);
            String seen = media.inventory().digest();
            assertRefused(HttpStatus.BAD_REQUEST, new RetiredMediaService.Deletion(null, seen));
            video(retired);
            assertRefused(HttpStatus.CONFLICT, new RetiredMediaService.Deletion(true, seen));
            assertEquals(2, bucket.size());
        });
    }

    @Test
    void keepsAFileWhoseContentNoLongerMatchesItsRecord() {
        rolledBack(() -> {
            UUID render = video(episode("EP006", "owner"));
            bucket.put(MediaObjectStore.videoKey(render), "d".repeat(64));
            assertRefused(HttpStatus.CONFLICT, new RetiredMediaService.Deletion(true, media.inventory().digest()));
            assertEquals(1, bucket.size());
        });
    }

    private void assertRefused(HttpStatus expected, RetiredMediaService.Deletion request) {
        var refusal = assertThrows(ResponseStatusException.class, () -> media.delete(request, AUDIT));
        assertEquals(expected, refusal.getStatusCode());
    }

    private void rolledBack(Runnable work) {
        new TransactionTemplate(new DataSourceTransactionManager(source)).executeWithoutResult(status -> {
            status.setRollbackOnly();
            work.run();
        });
    }

    private UUID episode(String key, String owner) {
        UUID id = UUID.randomUUID(), audit = UUID.randomUUID(), anchor = UUID.randomUUID();
        jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:project,:number,'Synthetic','VISUAL','DRAFT')")
                .param("id", anchor).param("project", PROJECT).param("number", "T" + anchor.toString().substring(0, 8)).update();
        jdbc.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:id,:episode,'VISUAL','FIXTURE',0,'[]',true)")
                .param("id", audit).param("episode", anchor).update();
        jdbc.sql("""
                insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,source_sha256,
                  original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
                values(:id,gen_random_uuid(),:key,'Synthetic','mediaos.episode-package.v1','fixture.json',:sha,'{}','{}',1,1,:issuer,:owner,:audit)
                """).param("id", id).param("key", key).param("sha", SHA).param("issuer", ISSUER).param("owner", owner).param("audit", audit).update();
        return id;
    }

    private UUID video(UUID packageId) {
        UUID id = UUID.randomUUID();
        String key = MediaObjectStore.videoKey(id);
        jdbc.sql("""
                insert into remotion_render(id,project_id,composition_id,render_key,engine_version,render_hash,profile,status,
                  width,height,fps,duration_in_frames,input_props,video_object_key,video_sha256,video_object_bytes,
                  video_storage_verified_at,video_retention_class)
                values(:id,:project,'synthetic','synthetic','synthetic',:hash,'REVIEW','SUCCEEDED',1920,1080,30,900,
                  jsonb_build_object('packageId',cast(:package as text),'shotKey','SHOT01'),:key,:sha,:bytes,now(),'DIRECTOR_REVIEW_PROTECTED')
                """).param("id", id).param("project", PROJECT).param("hash", id.toString()).param("package", packageId.toString())
                .param("key", key).param("sha", SHA).param("bytes", BYTES).update();
        bucket.put(key, SHA);
        return id;
    }

    private void lock(UUID packageId, String shot, UUID render) {
        jdbc.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:package,:shot,:render)")
                .param("package", packageId).param("shot", shot).param("render", render).update();
    }

    private String voice(UUID packageId, String episodeKey) {
        UUID shot = UUID.randomUUID(), take = UUID.randomUUID();
        String key = MediaObjectStore.voiceKey(episodeKey, "SHOT01", UUID.randomUUID(), take, "audio/mpeg");
        jdbc.sql("""
                insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
                values(:id,:package,'SHOT01',1,'Synthetic','Synthetic narration for tests','Neutral pace','{}',15)
                """).param("id", shot).param("package", packageId).update();
        jdbc.sql("""
                insert into episode_package_shot_revision(id,shot_id,revision,narration,voice_direction,actor_issuer,actor_subject)
                values(gen_random_uuid(),:shot,1,'Synthetic narration for tests','Neutral pace','fixture','fixture')
                """).param("shot", shot).update();
        jdbc.sql("""
                insert into episode_package_voice_take(id,shot_id,revision,take_number,content_type,file_name,model_id,voice_id,output_format,
                  generated_alignment,audio_object_key,audio_sha256,audio_size_bytes,storage_status)
                values(:id,:shot,1,1,'audio/mpeg','fixture.mp3','synthetic','synthetic','mp3','{"fixture":true}',:key,:sha,:bytes,'OBJECT_VERIFIED')
                """).param("id", take).param("shot", shot).param("key", key).param("sha", SHA).param("bytes", BYTES).update();
        bucket.put(key, SHA);
        return key;
    }

    /** The real store against an in-memory bucket. */
    private MediaObjectStore store() {
        S3Client client = mock(S3Client.class);
        when(client.headObject(any(HeadObjectRequest.class))).thenAnswer(call -> {
            String hash = bucket.get(call.<HeadObjectRequest>getArgument(0).key());
            if (hash == null) throw S3Exception.builder().statusCode(404).build();
            return HeadObjectResponse.builder().contentLength(BYTES).metadata(Map.of("sha256", hash)).build();
        });
        when(client.deleteObject(any(DeleteObjectRequest.class))).thenAnswer(call -> {
            bucket.remove(call.<DeleteObjectRequest>getArgument(0).key());
            return DeleteObjectResponse.builder().build();
        });
        MediaObjectStore store = new MediaObjectStore(false, true, "", "bucket", "", "", "");
        ReflectionTestUtils.setField(store, "client", client);
        return store;
    }

    private static void signIn(String subject) {
        Jwt jwt = Jwt.withTokenValue("test").header("alg", "none").claim("iss", ISSUER).subject(subject).build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_DIRECTOR"))));
    }
}
