package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class Ep004DirectorSimpleFilmControllerTest {
    private static Ep004DirectorSimpleFilmController.ShotLock locked(String shot) {
        return new Ep004DirectorSimpleFilmController.ShotLock(
            shot,UUID.nameUUIDFromBytes(shot.getBytes()),OffsetDateTime.now());
    }

    @Test void onlyVerifiableProductionCompositionsCanBeDirectorLocked() {
        assertEquals("EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL",
            Ep004DirectorSimpleFilmController.composition("SHOT01"));
        assertEquals("EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL",
            Ep004DirectorSimpleFilmController.composition("SHOT02"));
        assertEquals("EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL",
            Ep004DirectorSimpleFilmController.composition("SHOT03"));
        assertEquals("EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL",
            Ep004DirectorSimpleFilmController.composition("SHOT04"));
        assertThrows(ResponseStatusException.class,
            ()->Ep004DirectorSimpleFilmController.composition("../SHOT03"));
    }

    @Test void ep005UsesOnlyItsTwelveProductionCompositions() {
        for(int i=1;i<=12;i++){
            String shot=String.format(java.util.Locale.ROOT,"SHOT%02d",i);
            assertTrue(Ep004DirectorSimpleFilmController.composition("EP005",shot).startsWith("EP005-"+shot+"-"));
        }
        assertEquals("EP005-SHOT12-REUSE-FINALE-V1-VISUAL",
            Ep004DirectorSimpleFilmController.composition("EP005","SHOT12"));
        assertThrows(ResponseStatusException.class,()->Ep004DirectorSimpleFilmController.composition("EP005","SHOT13"));
        assertThrows(ResponseStatusException.class,()->Ep004DirectorSimpleFilmController.composition("EP006","SHOT01"));
    }

    @Test void ep0072OnlyAcceptsTheExactDirectorApprovedHistoricalV10Identity() {
        UUID packageId=UUID.fromString(Ep0072Shot01Timing.PACKAGE);
        UUID render=UUID.fromString(Ep0072Shot01Timing.DIRECTOR_APPROVED_RENDER);
        String commit=Ep0072Shot01Timing.DIRECTOR_APPROVED_VISUAL_COMMIT;
        assertEquals(Ep0072Shot01Timing.COMPOSITION,Ep004DirectorSimpleFilmController.composition("EP0072","SHOT01"));
        assertEquals(Ep0072Shot02Timing.COMPOSITION,Ep004DirectorSimpleFilmController.composition("EP0072","SHOT02"));
        assertEquals(Ep0072Shot03Timing.COMPOSITION,Ep004DirectorSimpleFilmController.composition("EP0072","SHOT03"));
        assertEquals(Ep0072Shot04Timing.COMPOSITION,Ep004DirectorSimpleFilmController.composition("EP0072","SHOT04"));
        assertThrows(ResponseStatusException.class,()->Ep004DirectorSimpleFilmController.composition("EP0072","SHOT05"));
        UUID third=UUID.fromString(Ep0072Shot03Timing.DIRECTOR_APPROVED_RENDER);
        String thirdCommit=Ep0072Shot03Timing.DIRECTOR_APPROVED_VISUAL_COMMIT;
        assertTrue(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT03",third,thirdCommit,846));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT03",third,thirdCommit,845));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT03",third,commit,846));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT03",UUID.randomUUID(),thirdCommit,846));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(UUID.randomUUID(),"SHOT03",third,thirdCommit,846));
        UUID second=UUID.fromString(Ep0072Shot02Timing.DIRECTOR_APPROVED_RENDER);
        String secondCommit=Ep0072Shot02Timing.DIRECTOR_APPROVED_VISUAL_COMMIT;
        assertTrue(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT02",second,secondCommit,1594));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT02",second,secondCommit,1593));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT02",second,commit,1594));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT01",second,secondCommit,1594));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(UUID.randomUUID(),"SHOT02",second,secondCommit,1594));
        assertTrue(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT01",render,commit,929));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT01",render,"f".repeat(40),929));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT01",UUID.randomUUID(),commit,929));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(UUID.randomUUID(),"SHOT01",render,commit,929));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT02",render,commit,929));
        assertFalse(Ep004DirectorSimpleFilmController.isApprovedEp0072Identity(packageId,"SHOT01",render,commit,930));
    }

    @Test void filmNeverSkipsAnUnapprovedOrMissingIntermediateShot() {
        var shot1=locked("SHOT01");
        var shot3=locked("SHOT03");
        assertEquals(List.of(shot1),Ep004DirectorSimpleFilmController.consecutive(
            List.of(shot1,shot3)));
        assertTrue(Ep004DirectorSimpleFilmController.consecutive(List.of(shot3)).isEmpty());
        var shot2=locked("SHOT02");
        assertEquals(List.of(shot1,shot2,shot3),
            Ep004DirectorSimpleFilmController.consecutive(List.of(shot3,shot1,shot2)));
        assertEquals(shot1.renderId()+","+shot2.renderId()+","+shot3.renderId(),
            Ep004DirectorSimpleFilmController.identity(List.of(shot1,shot2,shot3)));
    }

    @Test void fullVideoPlayerUrlChangesWhenANewFilmIsAssembled() {
        UUID packageId=UUID.randomUUID();
        UUID first=UUID.randomUUID();
        UUID second=UUID.randomUUID();
        String v1=Ep004DirectorSimpleFilmController.versionedFilmUrl(packageId,first);
        String v2=Ep004DirectorSimpleFilmController.versionedFilmUrl(packageId,second);
        assertNotEquals(v1,v2,"An updated film must remount the browser video player.");
        assertEquals(v1,Ep004DirectorSimpleFilmController.versionedFilmUrl(packageId,first),
                "Returning to the same saved film must keep an immutable URL.");
        assertTrue(v1.endsWith("?v="+first));
        assertTrue(v1.startsWith("/api/v1/episode-packages/"+packageId+"/film/video"));
    }

    @Test void fullFilmQueueStateNeverClaimsReadyBeforeActualVerifiedMaster() {
        var waiting=new Ep004DirectorSimpleFilmController.AssemblyState(
            "render-a,render-b","QUEUED",null);
        var running=new Ep004DirectorSimpleFilmController.AssemblyState(
            "render-a,render-b","RUNNING",null);
        var failed=new Ep004DirectorSimpleFilmController.AssemblyState(
            "render-a,render-b","ERROR","joining failed");
        assertEquals("WAITING_FOR_SHOT01",
            Ep004DirectorSimpleFilmController.filmState(false,0,waiting,"render-a,render-b"));
        assertEquals("ASSEMBLING",
            Ep004DirectorSimpleFilmController.filmState(false,2,waiting,"render-a,render-b"));
        assertEquals("ASSEMBLING",
            Ep004DirectorSimpleFilmController.filmState(false,2,running,"render-a,render-b"));
        assertEquals("ASSEMBLY_FAILED",
            Ep004DirectorSimpleFilmController.filmState(false,2,failed,"render-a,render-b"));
        assertEquals("ASSEMBLY_REQUIRED",
            Ep004DirectorSimpleFilmController.filmState(false,3,failed,
                "render-a,render-b,render-c"));
        assertEquals("ASSEMBLY_REQUIRED",
            Ep004DirectorSimpleFilmController.filmState(false,2,null,"render-a,render-b"));
        assertEquals("READY",
            Ep004DirectorSimpleFilmController.filmState(true,3,failed,"render-a,render-b"));
    }

    @Test void longFilmCapacityIsIndependentFromSmallIndividualShotBound() {
        assertEquals(256L*1024*1024,MediaObjectStore.MAX_VIDEO_BYTES);
        assertEquals(4L*1024*1024*1024,MediaObjectStore.MAX_FILM_BYTES);
        assertTrue(MediaObjectStore.MAX_FILM_BYTES>MediaObjectStore.MAX_VIDEO_BYTES);
    }

    @Test void renderFingerprintChangesIfDirectorRelocksOneShot() {
        var shot1=locked("SHOT01");
        var a=new Ep004DirectorSimpleFilmController.ShotLock(
            "SHOT02",UUID.randomUUID(),OffsetDateTime.now());
        var b=new Ep004DirectorSimpleFilmController.ShotLock(
            "SHOT02",UUID.randomUUID(),OffsetDateTime.now());
        assertNotEquals(Ep004DirectorSimpleFilmController.identity(List.of(shot1,a)),
            Ep004DirectorSimpleFilmController.identity(List.of(shot1,b)));
    }
}
