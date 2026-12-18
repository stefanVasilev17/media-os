package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class RemotionMotionCandidateCatalogTest {
    private final ObjectMapper mapper=new ObjectMapper();
    private final RemotionReusableAssetRegistry assets=new RemotionReusableAssetRegistry(mapper);

    private ObjectNode manifest() throws Exception {
        try(var in=new ClassPathResource("episode-production/remotion-motion-candidates-v1.json").getInputStream()){
            return (ObjectNode)mapper.readTree(new String(in.readAllBytes(),StandardCharsets.UTF_8));
        }
    }

    @Test void exposesSeventeenReviewOnlyPresetsWithExactAssetConstraints() throws Exception {
        var catalog=RemotionMotionCandidateCatalog.load(mapper,assets);
        var view=catalog.view();
        assertEquals(17,view.registeredPresets());
        assertEquals(26,view.targetAssets().get("ANY_CINEMATIC").size());
        assertEquals(18,view.targetAssets().get("V4_STATE").size());
        assertEquals(20,view.targetAssets().get("V4_PORT_PAIR").size());
        assertEquals(3,view.sources().size());
        assertEquals(30,view.fps());
        assertTrue(view.presets().stream().allMatch(p->RemotionMotionCandidateCatalog.REVIEW.equals(p.status())));
        assertEquals(view.catalogSha256(),RemotionMotionCandidateCatalog.load(mapper,assets).view().catalogSha256());
        assertEquals(52,assets.librarySize());
    }

    @Test void libraryFirstFindsAliasAndVersionAndNeverApprovesOrDuplicatesIncompatibleMotion() throws Exception {
        var c=RemotionMotionCandidateCatalog.load(mapper,assets);
        assertEquals("camera-focus@1",c.lookup("push in",null).candidate().id());
        assertEquals("REVIEW_EXISTING",c.lookup("reveal@1","client-laptop@3").resolution());
        assertEquals("REVIEW_VERSION_MISMATCH",c.lookup("focus@9",null).resolution());
        assertEquals("REVIEW_INCOMPATIBLE_TARGET",c.lookup("activate","client-laptop@3").resolution());
        assertEquals("REVIEW_INCOMPATIBLE_TARGET",c.lookup("request","payment-card@1").resolution());
        assertEquals("REVIEW_INCOMPATIBLE_TARGET",c.lookup("route select","database@1").resolution());
        assertEquals("REVIEW_EXISTING",c.lookup("route select","traffic-router@4").resolution());
        assertEquals("MISSING_BEHAVIOR",c.lookup("something_not_registered",null).resolution());
        assertThrows(IllegalArgumentException.class,()->c.lookup("../secrets",null));
    }

    @Test void rejectsPromotionAliasCollisionAndMissingPreset() throws Exception {
        var promoted=manifest();
        ((ObjectNode)promoted.path("presets").get(0)).put("status","DIRECTOR_LOCKED_REUSE_ONLY");
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,promoted.toString(),assets));
        var alias=manifest();
        ((ArrayNode)alias.path("presets").get(0).path("aliases")).add("WAIT");
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,alias.toString(),assets));
        var missing=manifest();
        ((ArrayNode)missing.path("presets")).remove(0);
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,missing.toString(),assets));
    }

    @Test void rejectsUnsafeSourceAndUnsupportedTargets() throws Exception {
        var source=manifest();
        ((ObjectNode)source.path("sources").get(0)).put("path","../../secrets");
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,source.toString(),assets));
        var badHash=manifest();
        ((ObjectNode)badHash.path("sources").get(0)).put("gitBlobSha","fake");
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,badHash.toString(),assets));
        var target=manifest();
        ((ArrayNode)target.path("targetAssets").path("V4_STATE")).set(0,mapper.getNodeFactory().textNode("payment-card@1"));
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,target.toString(),assets));
        var unknown=manifest();
        ((ArrayNode)unknown.path("targetAssets").path("ANY_CINEMATIC")).set(0,mapper.getNodeFactory().textNode("fake-component@1"));
        assertThrows(IllegalStateException.class,()->RemotionMotionCandidateCatalog.parse(mapper,unknown.toString(),assets));
        assertThrows(Exception.class,()->RemotionMotionCandidateCatalog.parse(mapper,manifest()+"{}",assets));
    }
}
