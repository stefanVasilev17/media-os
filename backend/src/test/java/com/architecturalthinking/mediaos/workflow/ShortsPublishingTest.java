package com.architecturalthinking.mediaos.workflow;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class ShortsPublishingTest {
    @Test void seedsOnlyExactKnownEp004AndNeverApproves(){
        var id=UUID.fromString("d11d02a2-b649-44c9-a022-4405149f675e");
        var reel=UUID.fromString("bc2e5257-d879-469d-9546-a9402daf4242");
        String sha="d93801a75e6cd3d691c3e764cb8874e66bb8ef8d4acf178d8e16e920304dfd9c";
        var m=Ep004ShortPublishingDrafts.forSource(id,sha,reel,"When Failover Spreads the Failure");
        assertEquals(1,m.priority());assertEquals(0,m.launchDay());assertFalse(m.approved());
        assertTrue(Ep004ShortPublishingDrafts.forSource(id,"a".repeat(64),reel,"When Failover Spreads the Failure").description().isEmpty());
        assertTrue(Ep004ShortPublishingDrafts.forSource(id,sha,UUID.randomUUID(),"When Failover Spreads the Failure").description().isEmpty());
    }
    @Test void validatesMetadataAndDoesNotApproveIncomplete(){
        String sha="d".repeat(64);
        assertThrows(ResponseStatusException.class,()->EpisodeReelService.validateShort(new EpisodeReelService.ShortChange(sha,0,"Title","","",1,0,true,true),1));
        assertThrows(ResponseStatusException.class,()->EpisodeReelService.validateShort(new EpisodeReelService.ShortChange(sha,0,"x".repeat(101),"Description","#Tag",1,0,true,true),1));
        assertThrows(ResponseStatusException.class,()->EpisodeReelService.validateShort(new EpisodeReelService.ShortChange(sha,0,"Title","Description","tag",1,0,true,true),1));
        assertThrows(ResponseStatusException.class,()->EpisodeReelService.validateShort(new EpisodeReelService.ShortChange(sha,0,"Title","Description","#Tag",1,-1,true,true),1));
        var m=EpisodeReelService.validateShort(new EpisodeReelService.ShortChange(sha,0,"Title","Description","#Tag   #SRE",1,0,true,true),1);
        assertEquals("#Tag #SRE",m.hashtags());assertTrue(m.approved());assertEquals(1,m.revision());
    }
}
