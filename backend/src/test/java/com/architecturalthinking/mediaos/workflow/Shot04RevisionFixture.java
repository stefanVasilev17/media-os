package com.architecturalthinking.mediaos.workflow;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Synthetic rows for the loopback-only PostgreSQL tests. No production media. */
public record Shot04RevisionFixture(UUID revision, UUID shot, UUID take, UUID locked, String base, String audio) {
    public static final UUID PACKAGE=UUID.fromString("9dac04aa-6177-4a24-8f82-3b76d9242c68");
    public static Shot04RevisionFixture insert(JdbcClient db, String actor, String base) {
        UUID audit=UUID.randomUUID(), project=UUID.randomUUID(), episode=UUID.randomUUID(), shot=UUID.randomUUID(),
            take=UUID.randomUUID(), locked=UUID.randomUUID(), revision=UUID.randomUUID();
        String audio="e".repeat(64);
        db.sql("insert into project(id,name,slug,status) values(:p,'Synthetic',:slug,'ACTIVE')")
            .param("p",project).param("slug",project.toString()).update();
        db.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:e,:p,'EP993','Synthetic','VISUAL','DRAFT')")
            .param("e",episode).param("p",project).update();
        db.sql("insert into production_preflight_audit(id,episode_id,scope,action_key,rule_count,rule_ids,passed) values(:a,:e,'VISUAL','FIXTURE',0,'[]',true)")
            .param("a",audit).param("e",episode).update();
        db.sql("""
            insert into episode_package_import(id,request_id,episode_key,title,schema_version,source_file_name,source_sha256,
              original_source_text,source_document,shot_count,beat_count,director_issuer,director_subject,preflight_audit_id)
            values(:p,gen_random_uuid(),'EP0072','Synthetic','mediaos.episode-package.v1','fixture.json',:sha,'{}','{}',1,1,'fixture','fixture',:a)
            """).param("p",PACKAGE).param("sha","d".repeat(64)).param("a",audit).update();
        db.sql("""
            insert into episode_package_shot(id,package_id,shot_key,shot_index,title,original_narration,original_voice_direction,original_visual_story,editorial_seconds)
            values(:s,:p,'SHOT04',4,'Synthetic','Synthetic narration for tests','Neutral pace','{}',15)
            """).param("s",shot).param("p",PACKAGE).update();
        db.sql("""
            insert into episode_package_shot_revision(id,shot_id,revision,narration,voice_direction,actor_issuer,actor_subject)
            values(gen_random_uuid(),:s,1,'Synthetic narration for tests','Neutral pace','fixture','fixture')
            """).param("s",shot).update();
        db.sql("""
            insert into episode_package_voice_take(id,shot_id,revision,take_number,content_type,file_name,model_id,voice_id,output_format,
              generated_alignment,audio_object_key,audio_sha256,audio_size_bytes,storage_status)
            values(:t,:s,1,1,'audio/wav','fixture.wav','synthetic','synthetic','wav','{"fixture":true}',:key,:sha,1024,'OBJECT_VERIFIED')
            """).param("t",take).param("s",shot).param("key","mediaos/media/voice/v1/EP0072/SHOT04/"+take+".wav").param("sha",audio).update();
        db.sql("""
            insert into episode_package_voice_choice(id,shot_id,revision,take_id,actor_issuer,actor_subject)
            values(gen_random_uuid(),:s,1,:t,'fixture','fixture')
            """).param("s",shot).param("t",take).update();
        db.sql("""
            insert into remotion_render(id,project_id,episode_id,composition_id,render_key,engine_version,render_hash,
              profile,status,width,height,fps,duration_in_frames)
            values(:l,:p,:e,'synthetic','synthetic','synthetic',:hash,'REVIEW','SUCCEEDED',1920,1080,30,30)
            """).param("l",locked).param("p",project).param("e",episode).param("hash",locked.toString()).update();
        db.sql("insert into episode_director_shot_lock(package_id,shot_key,render_id) values(:p,'SHOT04',:l)")
            .param("p",PACKAGE).param("l",locked).update();
        db.sql("""
            insert into ep0072_shot04_source_revision(id,shot_id,locked_render_id,voice_take_id,audio_sha,alignment,base_commit,actor_id,audit_id)
            values(:r,:s,:l,:t,:sha,'{"fixture":true}',:base,:actor,:a)
            """).param("r",revision).param("s",shot).param("l",locked).param("t",take).param("sha",audio)
            .param("base",base).param("actor",actor).param("a",audit).update();
        return new Shot04RevisionFixture(revision,shot,take,locked,base,audio);
    }
}
