package com.architecturalthinking.mediaos.remotion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.sql.Connection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs inside one transaction that is always rolled back. */
@EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = ".+")
class RemotionRenderRetentionPostgresTest {
    private static final String PREVIEW = "EP001-Voice-CurrentPreview";
    private static final UUID LOCKED_MASTER = UUID.fromString("fd1046d0-6b20-4267-8135-8b67add2ca33");

    private Connection connection;
    private SingleConnectionDataSource dataSource;
    private JdbcClient jdbc;

    @BeforeEach
    void begin() throws Exception {
        dataSource = new SingleConnectionDataSource(System.getenv("CI_POSTGRES_URL"), "media_os", "media_os", true);
        connection = dataSource.getConnection();
        connection.setAutoCommit(false);
        jdbc = JdbcClient.create(dataSource);
        jdbc.sql("alter table remotion_render disable trigger user").update();
    }

    @AfterEach
    void rollBack() throws Exception {
        connection.rollback();
        dataSource.destroy();
    }

    @Test
    void releasesOnlySupersededAndUnprotectedPayloads() {
        UUID superseded = render(UUID.randomUUID(), PREVIEW, 5, "SUCCEEDED", "{}");
        render(LOCKED_MASTER, PREVIEW, 4, "SUCCEEDED", "{}");
        UUID usedByQueue = render(UUID.randomUUID(), PREVIEW, 3, "SUCCEEDED", "{}");
        UUID current = render(UUID.randomUUID(), PREVIEW, 1, "SUCCEEDED", "{}");
        UUID unapproved = render(UUID.randomUUID(), "EP002-SHOT", 5, "SUCCEEDED", "{\"shotKey\":\"SHOT01\"}");
        UUID newerWithoutLock = render(UUID.randomUUID(), "EP002-SHOT", 1, "SUCCEEDED", "{\"shotKey\":\"SHOT01\"}");
        render(UUID.randomUUID(), "OTHER", 0, "QUEUED", "{\"source\":\"" + usedByQueue + "\"}");

        new RemotionRenderRetentionService(jdbc).pruneObsoleteRenderVersions();

        assertEquals(Set.of(LOCKED_MASTER, usedByQueue, current, unapproved, newerWithoutLock),
                jdbc.sql("select id from remotion_render where video_data is not null and status='SUCCEEDED'")
                        .query(UUID.class).list().stream().collect(Collectors.toSet()));
        assertEquals("SUCCEEDED", jdbc.sql("select status from remotion_render where id=:id")
                .param("id", superseded).query(String.class).single());
    }

    private UUID render(UUID id, String composition, int ageInDays, String status, String props) {
        jdbc.sql("""
                insert into remotion_render(id,project_id,composition_id,render_key,engine_version,input_props,
                    render_hash,profile,status,width,height,fps,duration_in_frames,video_data,created_at)
                values(:id,'11111111-1111-1111-1111-111111111111',:composition,:key,'test',:props::jsonb,
                    :hash,'REVIEW',:status,1920,1080,30,300,'\\x00'::bytea,now()-make_interval(days=>:age))
                """)
                .param("id", id).param("composition", composition).param("key", id.toString())
                .param("props", props).param("hash", (id.toString() + id).replace("-", ""))
                .param("status", status).param("age", ageInDays).update();
        return id;
    }
}
