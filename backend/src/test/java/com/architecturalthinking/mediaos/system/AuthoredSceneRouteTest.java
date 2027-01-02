package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.springframework.util.AntPathMatcher;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class AuthoredSceneRouteTest {
    private static boolean allowed(String suffix) { return allowedInPackage("shots/"+suffix); }
    private static boolean allowedInPackage(String suffix) {
        var matcher=new AntPathMatcher();
        return Arrays.stream(EpisodeFactoryDirectorRoutes.POST_PATHS).anyMatch(p->matcher.match(p,
            "/api/v1/episode-packages/11111111-2222-3333-4444-555555555555/"+suffix));
    }
    @Test void theDirectorCanApproveTheFinalAssemblyThroughOneExactRoute() {
        assertTrue(allowedInPackage("film/assemble"));
        for(String bad:new String[]{"film","film/assemble/now","film/assemble-all","film/download","film/x/assemble"})
            assertFalse(allowedInPackage(bad),bad);
    }
    @Test void renderAllHasFourExactActionsAndNothingBroader() {
        for(String good:new String[]{"render-all","render-all/stop","render-all/close","render-all/lock"})assertTrue(allowedInPackage(good),good);
        for(String bad:new String[]{"render-all/start","render-all/lock/all","render-all/SHOT01","render-all/stop/now","render"})
            assertFalse(allowedInPackage(bad),bad);
    }
    @Test void allVoicesHaveThreeExactActionsAndNothingBroader() {
        for(String good:new String[]{"voice-all","voice-all/stop","voice-all/approve"})assertTrue(allowedInPackage(good),good);
        for(String bad:new String[]{"voice-all/start","voice-all/approve/all","voice-all/SHOT01","voice"})
            assertFalse(allowedInPackage(bad),bad);
    }
    @Test void everyShotUsesOneExactRenderRouteAndNothingBroader() {
        for(String shot:new String[]{"SHOT01","SHOT05","SHOT12"})assertTrue(allowed(shot+"/scene-render"));
        for(String bad:new String[]{"SHOT05/scene-render/lock","SHOT05/scene-render-all","SHOT05","SHOT05/x/scene-render"})
            assertFalse(allowed(bad),bad);
    }
}
