package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every episode keeps the exact address it had when each SHOT owned a controller. */
class DedicatedShotRenderControllerTest {
    private static final UUID AUDIT = UUID.randomUUID();
    private static final String SHOTS = "/api/v1/episode-packages/" + UUID.randomUUID() + "/shots/";
    private static final String APPROVAL = "{\"requestId\":\"" + UUID.randomUUID() + "\",\"maximumFrames\":900}";

    private final MockMvc http = MockMvcBuilders.standaloneSetup(new DedicatedShotRenderController(Stream.of(
            shots("EP004", 15), shots("EP005", 12), shots("EP006", 1), shots("EP007", 6), shots("EP0072", 3))
            .flatMap(List::stream).toList())).build();

    @ParameterizedTest
    @CsvSource({"EP004,15,''", "EP005,12,premium-", "EP006,1,ep006-", "EP007,6,ep007-", "EP0072,3,ep0072-"})
    void everyShotAnswersOnItsOwnPrefix(String episode, int count, String prefix) throws Exception {
        for (int shot = 1; shot <= count; shot++) {
            String key = "%02d".formatted(shot), composition = episode + "-SHOT" + key + "-X", path = SHOTS + "SHOT" + key + "/" + prefix;
            http.perform(get(path + "render-readiness")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.readiness").value(composition)).andExpect(jsonPath("$.source").value(""));
            http.perform(get(path + "render-status")).andExpect(jsonPath("$.latest").value(composition));
            http.perform(approve(path)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.queued").value(composition)).andExpect(jsonPath("$.audit").value(AUDIT.toString()));
        }
        http.perform(get(SHOTS + "SHOT%02d/".formatted(count + 1) + prefix + "render-readiness")).andExpect(status().isNotFound());
    }

    @Test
    void aRenderWithoutDirectorAuditIsRefused() throws Exception {
        http.perform(post(SHOTS + "SHOT01/render").contentType(MediaType.APPLICATION_JSON).content(APPROVAL))
                .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @CsvSource({"SHOT01/ep008-render", "SHOT1/render", "shot01/render", "SHOT01/render/extra", "SHOT01/scene-render"})
    void otherAddressesAreNotCaptured(String path) throws Exception {
        http.perform(approve(SHOTS + path.replaceAll("render$", "")).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder approve(String path) {
        return post(path + "render").contentType(MediaType.APPLICATION_JSON).content(APPROVAL)
                .requestAttr("MEDIA_OS_CREATION_PREFLIGHT", Map.of("auditId", AUDIT));
    }

    private static List<DedicatedShotRender> shots(String episode, int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(shot -> shot("%s-SHOT%02d-X".formatted(episode, shot))).toList();
    }

    private static DedicatedShotRender shot(String composition) {
        return new DedicatedShotRender() {
            public String composition() { return composition; }
            public Object readiness(UUID packageId, String source) { return Map.of("readiness", composition, "source", source); }
            public Map<String, Object> latest(UUID packageId) { return Map.of("latest", composition); }
            public Map<String, Object> queue(UUID packageId, CpuRequest request, UUID auditId) {
                return Map.of("queued", composition, "audit", auditId);
            }
        };
    }
}
