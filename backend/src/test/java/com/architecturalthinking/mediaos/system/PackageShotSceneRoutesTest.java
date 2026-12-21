package com.architecturalthinking.mediaos.system;

import org.junit.jupiter.api.Test;
import org.springframework.util.AntPathMatcher;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class PackageShotSceneRoutesTest {
    @Test void onlyExactRsaSceneChatMutationPathsMatch() {
        var matcher=new AntPathMatcher();
        var paths=Arrays.asList(EpisodeFactoryDirectorRoutes.POST_PATHS);
        String root="/api/v1/episode-packages/11111111-2222-3333-4444-555555555555/shots/";
        for(String suffix:new String[]{"preview","run","render","lock"}) {
            assertTrue(paths.stream().anyMatch(p->matcher.match(p,root+"SHOT06/scene-chat/"+suffix)));
            assertFalse(paths.stream().anyMatch(p->matcher.match(p,root+"SHOT05/scene-chat/"+suffix)));
        }
        assertFalse(paths.stream().anyMatch(p->matcher.match(p,root+"SHOT06/scene-chat/arbitrary")));
    }
}
