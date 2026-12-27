package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches=".+")
class Ep0072DirectorLockPostgresTest {
    @Test void exactApprovedLockAndFullVideoAreAtomicCreateOnlyAndIdempotent(){
        String url=System.getenv("CI_POSTGRES_URL"),schema="ep0072_lock_"+UUID.randomUUID().toString().replace("-","");
        var base=new DriverManagerDataSource(url,"media_os","media_os");
        var root=new JdbcTemplate(base);root.execute("create schema "+schema);
        try{
            var ds=new DriverManagerDataSource(url+(url.contains("?")?"&":"?")+"currentSchema="+schema,"media_os","media_os");
            var sql=new JdbcTemplate(ds);
            sql.execute("create table episode_director_shot_lock(package_id uuid,shot_key text,render_id uuid,locked_at timestamptz not null default now(),primary key(package_id,shot_key))");
            sql.execute("create table episode_director_film(package_id uuid primary key,film_id uuid unique,object_key text,sha256 text,byte_count bigint,shot_count int,render_ids text,duration_in_frames int)");
            var controller=new Ep004DirectorSimpleFilmController(JdbcClient.create(ds),mock(MediaObjectStore.class));
            UUID packageId=UUID.fromString(Ep0072Shot01Timing.PACKAGE);
            UUID render=UUID.fromString(Ep0072Shot01Timing.DIRECTOR_APPROVED_RENDER);
            var source=new Ep004DirectorSimpleFilmController.VideoSource("SHOT01",render,MediaObjectStore.videoKey(render),"a".repeat(64),2048,929,
                Ep0072Shot01Timing.DIRECTOR_APPROVED_VISUAL_COMMIT,UUID.randomUUID().toString(),1);
            UUID other=UUID.randomUUID();
            sql.update("insert into episode_director_film values(?,?,?,?,?,?,?,?)",packageId,UUID.randomUUID(),"other","b".repeat(64),2048,1,other.toString(),929);
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072(packageId,source));
            assertEquals(0,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            sql.update("delete from episode_director_film");
            sql.update("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(?,?,?)",packageId,"SHOT01",other);
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072(packageId,source));
            assertEquals(other,sql.queryForObject("select render_id from episode_director_shot_lock",UUID.class));
            assertEquals(0,sql.queryForObject("select count(*) from episode_director_film",Integer.class));
            sql.update("delete from episode_director_shot_lock");
            controller.lockEp0072(packageId,source);
            var lockedAt=sql.queryForMap("select locked_at from episode_director_shot_lock").get("locked_at");
            UUID film=sql.queryForObject("select film_id from episode_director_film",UUID.class);
            controller.lockEp0072(packageId,source);
            assertEquals(1,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            assertEquals(1,sql.queryForObject("select count(*) from episode_director_film",Integer.class));
            assertEquals(lockedAt,sql.queryForMap("select locked_at from episode_director_shot_lock").get("locked_at"));
            assertEquals(film,sql.queryForObject("select film_id from episode_director_film",UUID.class));
            assertEquals(render,sql.queryForObject("select render_id from episode_director_shot_lock",UUID.class));
            assertEquals(render.toString(),sql.queryForObject("select render_ids from episode_director_film",String.class));
            assertEquals(source.objectKey(),sql.queryForObject("select object_key from episode_director_film",String.class));
            assertEquals(929,sql.queryForObject("select duration_in_frames from episode_director_film",Integer.class));
            UUID second=UUID.fromString(Ep0072Shot02Timing.DIRECTOR_APPROVED_RENDER);
            var shot2=new Ep004DirectorSimpleFilmController.VideoSource("SHOT02",second,MediaObjectStore.videoKey(second),"c".repeat(64),4096,1594,
                Ep0072Shot02Timing.DIRECTOR_APPROVED_VISUAL_COMMIT,UUID.randomUUID().toString(),1);
            var originalFilm=sql.queryForMap("select * from episode_director_film");
            sql.update("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(?,?,?)",packageId,"SHOT02",other);
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot02(packageId,source,shot2));
            assertEquals(other,sql.queryForObject("select render_id from episode_director_shot_lock where shot_key='SHOT02'",UUID.class));
            sql.update("delete from episode_director_shot_lock where shot_key='SHOT02'");
            sql.update("update episode_director_film set sha256=?","d".repeat(64));
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot02(packageId,source,shot2));
            assertEquals(1,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            sql.update("update episode_director_film set sha256=?",source.sha256());
            controller.lockEp0072Shot02(packageId,source,shot2);
            var secondLockedAt=sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT02'").get("locked_at");
            controller.lockEp0072Shot02(packageId,source,shot2);
            controller.lockEp0072(packageId,source);
            assertEquals(2,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            assertEquals(second,sql.queryForObject("select render_id from episode_director_shot_lock where shot_key='SHOT02'",UUID.class));
            assertEquals(secondLockedAt,sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT02'").get("locked_at"));
            assertEquals(lockedAt,sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT01'").get("locked_at"));
            assertEquals(originalFilm,sql.queryForMap("select * from episode_director_film"));
            UUID third=UUID.fromString(Ep0072Shot03Timing.DIRECTOR_APPROVED_RENDER);
            var shot3=new Ep004DirectorSimpleFilmController.VideoSource("SHOT03",third,MediaObjectStore.videoKey(third),"e".repeat(64),2044877,846,
                Ep0072Shot03Timing.DIRECTOR_APPROVED_VISUAL_COMMIT,Ep0072Shot03Timing.DIRECTOR_APPROVED_TAKE,1);
            sql.update("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(?,?,?)",packageId,"SHOT03",other);
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot03(packageId,source,shot2,shot3));
            assertEquals(other,sql.queryForObject("select render_id from episode_director_shot_lock where shot_key='SHOT03'",UUID.class));
            sql.update("delete from episode_director_shot_lock where shot_key='SHOT03'");
            sql.update("update episode_director_film set sha256=?","d".repeat(64));
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot03(packageId,source,shot2,shot3));
            assertEquals(2,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            sql.update("update episode_director_film set sha256=?",source.sha256());
            sql.update("delete from episode_director_shot_lock where shot_key='SHOT02'");
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot03(packageId,source,shot2,shot3));
            assertEquals(1,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            controller.lockEp0072Shot02(packageId,source,shot2);
            var restoredSecond=sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT02'").get("locked_at");
            controller.lockEp0072Shot03(packageId,source,shot2,shot3);
            var thirdLockedAt=sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT03'").get("locked_at");
            controller.lockEp0072Shot03(packageId,source,shot2,shot3);
            controller.lockEp0072Shot02(packageId,source,shot2);
            controller.lockEp0072(packageId,source);
            assertEquals(3,sql.queryForObject("select count(*) from episode_director_shot_lock",Integer.class));
            assertEquals(third,sql.queryForObject("select render_id from episode_director_shot_lock where shot_key='SHOT03'",UUID.class));
            assertEquals(thirdLockedAt,sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT03'").get("locked_at"));
            assertEquals(restoredSecond,sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT02'").get("locked_at"));
            assertEquals(lockedAt,sql.queryForMap("select locked_at from episode_director_shot_lock where shot_key='SHOT01'").get("locked_at"));
            assertEquals(originalFilm,sql.queryForMap("select * from episode_director_film"));

            // Isolated fixture for the canonical write boundary. The actual receipt view
            // and typed FK are migrated/tested separately in PackageSceneMigrationPostgresTest.
            sql.execute("""
                create table ep0072_shot04_visual_lock_candidate(
                    package_id uuid,shot_id uuid,render_id uuid,actor_id text,actor_issuer text,actor_subject text,
                    video_sha256 text,video_object_key text,video_object_bytes bigint,duration_in_frames int,
                    source_commit text,voice_take_id uuid,script_revision int)
                """);
            sql.execute("""
                create function universal_scene_package_predecessor_chain(shot uuid) returns boolean language sql stable as $fixture$
                    select (select count(*) from episode_director_shot_lock)=3 and exists(
                      select 1 from episode_director_shot_lock where shot_key='SHOT03'
                        and render_id='78328b4d-6d3f-48e9-8ea9-5dc4beb86500'::uuid)
                $fixture$
                """);
            UUID fourth=UUID.randomUUID(),fourthTake=UUID.randomUUID();
            var shot4=new Ep004DirectorSimpleFilmController.VideoSource("SHOT04",fourth,MediaObjectStore.videoKey(fourth),"f".repeat(64),2048,1593,
                "a".repeat(40),fourthTake.toString(),1);
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot04(packageId,shot4,"director","issuer","subject"));
            sql.update("insert into ep0072_shot04_visual_lock_candidate values(?,?,?,?,?,?,?,?,?,?,?,?,?)",packageId,UUID.randomUUID(),fourth,"director","issuer","subject",
                shot4.sha256(),shot4.objectKey(),shot4.bytes(),shot4.frames(),shot4.sourceCommit(),fourthTake,shot4.scriptRevision());
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot04(packageId,shot4,"director","issuer","other"));
            sql.update("delete from episode_director_shot_lock where shot_key='SHOT03'");
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot04(packageId,shot4,"director","issuer","subject"));
            controller.lockEp0072Shot03(packageId,source,shot2,shot3);
            var priorLocks=sql.queryForList("select * from episode_director_shot_lock order by shot_key");
            controller.lockEp0072Shot04(packageId,shot4,"director","issuer","subject");
            var fourLocks=sql.queryForList("select * from episode_director_shot_lock order by shot_key");
            assertEquals(4,fourLocks.size());
            assertEquals(priorLocks,fourLocks.subList(0,3));
            assertEquals(fourth,sql.queryForObject("select render_id from episode_director_shot_lock where shot_key='SHOT04'",UUID.class));
            controller.lockEp0072Shot04(packageId,shot4,"director","issuer","subject");
            assertThrows(ResponseStatusException.class,()->controller.lockEp0072Shot04(packageId,shot4,"director","issuer","other"));
            controller.lockEp0072Shot03(packageId,source,shot2,shot3);
            controller.lockEp0072Shot02(packageId,source,shot2);
            controller.lockEp0072(packageId,source);
            assertEquals(fourLocks,sql.queryForList("select * from episode_director_shot_lock order by shot_key"));
            assertEquals(originalFilm,sql.queryForMap("select * from episode_director_film"));
        }finally{root.execute("drop schema "+schema+" cascade");}
    }
}
