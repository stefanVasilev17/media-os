package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FactoryVideoContractTest {
    private final ObjectMapper mapper = new ObjectMapper();

    private String scene(String shape, String extras) {
        return "```native-scene\n{\"beats\":[{\"anchor\":\"request\",\"objects\":[{\"shape\":\""+shape+"\",\"x\":0,\"y\":0,\"z\":0,\"color\":\"#27DCE7\""+extras+"}],\"cameraZoom\":1.08}]}\n```";
    }

    @Test void actualRegistryIdsAndBounds() {
        for (String id : FactoryShotSceneCompiler.PREMIUM_SHAPES) {
            var beat = FactoryShotSceneCompiler.nativeBeats(mapper, scene(id,",\"scale\":0.65,\"state\":\"active\",\"yaw\":0.3")).getFirst();
            assertEquals(id, beat.objects().getFirst().shape());
            assertEquals(1.08, beat.cameraZoom().doubleValue());
        }
        assertThrows(ResponseStatusException.class, () -> FactoryShotSceneCompiler.nativeBeats(mapper, scene("bank-issuer@1",",\"scale\":4")));
        assertThrows(ResponseStatusException.class, () -> FactoryShotSceneCompiler.nativeBeats(mapper, scene("bank-issuer@1",",\"code\":\"arbitrary\"")));
        assertThrows(ResponseStatusException.class, () -> FactoryShotSceneCompiler.nativeBeats(mapper, scene("box",",\"state\":\"active\"")));
        assertThrows(ResponseStatusException.class, () -> FactoryShotSceneCompiler.nativeBeats(mapper, scene("unknown@1","")));
        assertNull(FactoryShotSceneCompiler.nativeBeats(mapper,scene("box","")).getFirst().objects().getFirst().state());
    }

    @Test void packageMappingPreservesNarrationAndProvenance() throws Exception {
        var document = mapper.readTree("""
                {"episode":{"targetDurationSeconds":600},"visualIdentity":{"styleReference":"premium"},
                "shots":[{"shotKey":"SHOT01","title":"Input","narration":"Exact approved words.",
                "voiceDirection":"Calm","editorialDurationSeconds":60,"visualGoal":"A request","beats":[{"anchor":"Exact approved words."}]},
                {"shotKey":"SHOT02","title":"Processing","narration":"Second exact text.",
                "voiceDirection":"Calm","editorialDurationSeconds":90,"visualGoal":"A response"}]}
                """);
        var source = new EpisodePackageValidator.Validated(document,"EP009","Example episode","a".repeat(64),2,1);
        UUID id = UUID.randomUUID();
        var script = FactoryPackageDrafts.build(source,id,"SCRIPT");
        var timeline = (List<?>) script.get("timeline");
        var shot = (Map<?,?>) timeline.get(0);
        assertEquals("Exact approved words.",shot.get("narration"));
        assertEquals(60,shot.get("endSecond"));
        assertEquals(60,((Map<?,?>)timeline.get(1)).get("startSecond"));
        assertEquals(id.toString(),script.get("sourcePackageId"));
        assertEquals(source.sha256(),script.get("sourcePackageSha256"));
        var scene = FactoryPackageDrafts.build(source,id,"SCENE");
        var visual = (Map<?,?>)((List<?>)scene.get("shots")).getFirst();
        assertTrue(visual.get("visualPlanMarkdown").toString().contains("Exact approved words."));
        assertThrows(IllegalArgumentException.class, () -> FactoryPackageDrafts.build(source,id,"VOICE"));
    }
}
