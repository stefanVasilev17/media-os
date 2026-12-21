package com.architecturalthinking.mediaos.workflow;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CI_POSTGRES_URL",matches="jdbc:postgresql://(localhost|127\\.0\\.0\\.1):5432/media_os")
class PackageSceneMigrationPostgresTest {
    @Test void migrateAndReuseOnlyExactApprovedVoice() {
        var ds=new DriverManagerDataSource(System.getenv("CI_POSTGRES_URL"),"media_os","media_os");
        Flyway.configure().dataSource(ds).load().migrate();
        var jdbc=JdbcClient.create(ds);
        new TransactionTemplate(new DataSourceTransactionManager(ds)).executeWithoutResult(tx->{
            tx.setRollbackOnly();
            UUID ep=UUID.randomUUID(),project=UUID.randomUUID(),take=UUID.randomUUID();
            jdbc.sql("insert into project(id,name,slug,status) values(:id,'fixture',:slug,'ACTIVE')")
                .param("id",project).param("slug",project.toString()).update();
            jdbc.sql("insert into episode(id,project_id,episode_number,title,current_stage,status) values(:id,:p,'EP994','Voice reuse fixture','VISUAL','DRAFT')")
                .param("id",ep).param("p",project).update();
            String shot="SHOT 01";
            for(int i=1;i<=4;i++)jdbc.sql("""
                    insert into episode_shot_revision(id,episode_id,shot_key,revision,based_on_script_revision,status,
                        narration,voice_direction,is_current)
                    values(gen_random_uuid(),:ep,:shot,:rev,1,'LOCKED',:narration,:direction,:current)
                    """).param("ep",ep).param("shot",shot).param("rev",i)
                    .param("narration",i==3?"different":"same").param("direction",i==4?"different":"same")
                    .param("current",i==4).update();
            RevisionVoiceFixture.insert(jdbc,ep,"EP994",shot,take,true);
            assertEquals(take,jdbc.sql("""
                    select take_id from episode_revision_effective_voice where episode_id=:ep and shot_key=:shot and target_revision=2
                    """).param("ep",ep).param("shot",shot).query(UUID.class).single());
            assertEquals(0,jdbc.sql("select count(*) from episode_revision_effective_voice where episode_id=:ep and target_revision in (3,4)")
                    .param("ep",ep).query(Integer.class).single());
            assertEquals(1,jdbc.sql("select count(*) from episode_revision_voice_take where episode_id=:ep").param("ep",ep).query(Integer.class).single());
            assertNotNull(jdbc.sql("select to_regclass('episode_package_scene_render')::text").query(String.class).single());
        });
    }
}
