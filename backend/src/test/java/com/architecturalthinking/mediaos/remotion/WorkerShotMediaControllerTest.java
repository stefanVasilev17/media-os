package com.architecturalthinking.mediaos.remotion;

import com.architecturalthinking.mediaos.system.WorkloadRoute;
import com.architecturalthinking.mediaos.workflow.MediaObjectStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WorkerShotMediaControllerTest {
    private static final String COMMIT = "26e71933a66fa36566b720e149cc1ada56b1c27b";
    private static final String ROUTES = "/api/v1/remotion/renders/worker/";
    private static final UUID RENDER = UUID.randomUUID();

    private final JdbcClient jdbc = mock(JdbcClient.class);
    private final MediaObjectStore store = mock(MediaObjectStore.class);
    private final WorkerShotMediaController controller =
            new WorkerShotMediaController(jdbc, store, new WorkerAuthentication("secret-key"));

    @Test
    void rejectedWorkerCannotReadMediaOrQueryItsPrivateManifest() {
        for (String key : new String[]{null, "", "wrong-key"}) assertForbidden(key, "worker", COMMIT);
        assertForbidden("secret-key", "worker", "mismatched");
        assertForbidden("secret-key", null, COMMIT);
        assertForbidden("secret-key", "w".repeat(161), COMMIT);
        verifyNoInteractions(jdbc, store);
    }

    @Test
    void emptyServerSecretRejectsEveryWorker() {
        assertThrows(ResponseStatusException.class,
                () -> new WorkerAuthentication(" ").require("", "worker", COMMIT));
    }

    @Test
    void exactRoutesReachTheControllerAndUnknownShotsAnswer404() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).build();
        for (String operation : operations())
            mvc.perform(get(ROUTES + RENDER + "/" + operation)).andExpect(status().isForbidden());
        for (String unknown : List.of("ep004-shot16-selected-voice", "ep004-shot02-previous-video",
                "ep005-shot01-previous-video", "ep008-shot01-selected-voice"))
            mvc.perform(get(ROUTES + RENDER + "/" + unknown).header("X-Media-OS-Worker-Key", "secret-key")
                            .header("X-Media-OS-Worker", "worker").header("X-Media-OS-Worker-Source-Sha", COMMIT))
                    .andExpect(status().isNotFound());
        verifyNoInteractions(jdbc, store);
    }

    @Test
    void workerAllowListMatchesTheShotCatalogue() {
        List<String> operations = operations();
        assertEquals(70, operations.size());
        for (String operation : operations)
            assertNotNull(WorkloadRoute.resolve("GET", ROUTES + RENDER + "/" + operation), operation);
        assertNull(WorkloadRoute.resolve("GET", ROUTES + RENDER + "/ep004-shot02-previous-video"));
        assertNull(WorkloadRoute.resolve("GET", ROUTES + RENDER + "/ep004-shot16-selected-voice"));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "CI_POSTGRES_URL", matches = ".+")
    void everyMediaQueryIsValidAgainstTheMigratedSchema() {
        JdbcClient database = JdbcClient.create(new DriverManagerDataSource(
                System.getenv("CI_POSTGRES_URL"), "media_os", "media_os"));
        RunningRender render = new RunningRender(RENDER, "worker", COMMIT);
        for (DedicatedShot shot : DedicatedShot.all()) {
            ShotVoiceQuery voice = new ShotVoiceQuery(shot, render);
            assertEquals(0, database.sql(voice.sql()).params(voice.where().values()).query().listOfRows().size());
            if (!shot.continuesPrevious()) continue;
            ShotPredecessorQuery previous = new ShotPredecessorQuery(shot, render);
            assertEquals(0, database.sql(previous.sql()).params(previous.where().values())
                    .query().listOfRows().size());
        }
    }

    private void assertForbidden(String key, String worker, String commit) {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.selectedVoice(RENDER, "ep004", "shot01", key, worker, commit)).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> controller.previousVideo(RENDER, "ep004", "shot03", key, worker, commit)).getStatusCode());
    }

    private static List<String> operations() {
        List<String> operations = new ArrayList<>();
        for (DedicatedShot shot : DedicatedShot.all()) {
            operations.add(shot.slug() + "-selected-voice");
            if (shot.continuesPrevious()) operations.add(shot.slug() + "-previous-video");
        }
        return operations;
    }
}
