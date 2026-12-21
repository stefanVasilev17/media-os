package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class Ep006Shot01SemanticCueTest {
    @Test
    void exactLockedNarrationProducesThirteenOrderedCuesFromProviderFixture() throws Exception {
        var mapper=new ObjectMapper();
        String source;
        try(var in=getClass().getResourceAsStream("/ep006-director-locked-package-v1.json")){
            source=in!=null?new String(in.readAllBytes(),StandardCharsets.UTF_8):Files.readString(Path.of("..","docs","episodes","ep006","EP006_Director_Locked_Episode_Package_v1.json"));
        }
        var shot=mapper.readTree(source).path("shots").get(0);
        String narration=shot.path("narration").asText();
        assertEquals(Ep006Shot01DirectorRenderService.NARRATION_SHA,EpisodePackageValidator.sha256(narration));
        var payload=mapper.createObjectNode();
        var alignment=payload.putObject("alignment");
        var chars=alignment.putArray("characters");
        var starts=alignment.putArray("character_start_times_seconds");
        var ends=alignment.putArray("character_end_times_seconds");
        for(int i=0;i<narration.length();i++){
            chars.add(narration.substring(i,i+1));starts.add(.15+i*.065);ends.add(.21+i*.065);
        }
        var service=new Ep006Shot01DirectorRenderService(null,mapper,null,null,new EpisodePackageCueTimingVerifier(mapper),"");
        var selected=new Ep006Shot01DirectorRenderService.Selected(Ep006Shot01DirectorRenderService.SOURCE_SHA,shot.toString(),1,narration,UUID.randomUUID(),"STANDARD",payload.toString(),new BigDecimal("38.960"),null,null,Ep006Shot01DirectorRenderService.NARRATION_SHA,false);
        var blockers=new ArrayList<String>();
        var cues=service.alignedCues(selected,1169,blockers);
        assertTrue(blockers.isEmpty(),blockers.toString());
        assertEquals(13,cues.size());
        for(var anchor:Ep006Shot01DirectorRenderService.SEMANTIC_ANCHORS){
            int index=narration.indexOf(anchor.get("cueAnchor"));
            assertTrue(index>=0);
            assertEquals((int)Math.round(Math.round((.15+index*.065)*1000)/1000d*30),cues.get(anchor.get("beatId")));
        }
        var bad=new Ep006Shot01DirectorRenderService.Selected(selected.sourceSha(),selected.storyJson(),1,narration,selected.takeId(),"STANDARD","{}",selected.duration(),null,null,selected.spokenSha(),false);
        blockers.clear();
        assertTrue(service.alignedCues(bad,1169,blockers).isEmpty());
        assertFalse(blockers.isEmpty());
    }
}
