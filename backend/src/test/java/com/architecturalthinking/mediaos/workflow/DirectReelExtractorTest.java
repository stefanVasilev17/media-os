package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class DirectReelExtractorTest {
    @TempDir Path temp;

    @Test void exactFrameIntervalAndLimits(){
        assertDoesNotThrow(()->DirectReelExtractor.validateRange(14096,16702,34651));
        assertThrows(IllegalArgumentException.class,()->DirectReelExtractor.validateRange(-1,10,100));
        assertThrows(IllegalArgumentException.class,()->DirectReelExtractor.validateRange(10,10,100));
        assertThrows(IllegalArgumentException.class,()->DirectReelExtractor.validateRange(0,5401,6000));
        assertThrows(IllegalArgumentException.class,()->DirectReelExtractor.validateRange(10,101,100));
        assertEquals("1.033333333",DirectReelExtractor.seconds(31));
    }
    @Test void exactDirectorAuditAndProtectedByteRanges(){
        var req=new MockHttpServletRequest();
        assertThrows(ResponseStatusException.class,()->EpisodeReelController.audit(req));
        UUID audit=UUID.randomUUID();
        req.setAttribute("MEDIA_OS_CREATION_PREFLIGHT",Map.of("auditId",audit));
        assertEquals(audit,EpisodeReelController.audit(req));
        assertEquals(new EpisodeReelController.Range(0,999),EpisodeReelController.range(null,1000));
        assertEquals(new EpisodeReelController.Range(10,19),EpisodeReelController.range("bytes=10-19",1000));
        assertEquals(new EpisodeReelController.Range(900,999),EpisodeReelController.range("bytes=-100",1000));
        assertThrows(ResponseStatusException.class,()->EpisodeReelController.range("bytes=0-1,4-5",1000));
        assertThrows(ResponseStatusException.class,()->EpisodeReelController.range("bytes=1000-",1000));
    }
    @Test void extractsNonKeyframeIntervalFromRealMp4WithoutChangingMaster() throws Exception{
        Path source=temp.resolve("source.mp4"),output=temp.resolve("reel.mp4");
        var p=new ProcessBuilder("ffmpeg","-v","error","-nostdin","-f","lavfi","-i",
            "testsrc2=size=1920x1080:rate=30","-f","lavfi","-i","sine=frequency=550:sample_rate=48000",
            "-t","3","-c:v","libx264","-preset","ultrafast","-threads:v","2","-g","60","-pix_fmt","yuv420p",
            "-c:a","aac","-movflags","+faststart","-y",source.toString())
            .redirectErrorStream(true).redirectOutput(temp.resolve("fixture.log").toFile()).start();
        assertTrue(p.waitFor(60,TimeUnit.SECONDS));
        assertEquals(0,p.exitValue());
        String sha=MediaObjectStore.sha256(source);
        String method=DirectReelExtractor.extract(source,output,17,62,90);
        assertEquals("TECHNICAL_ENCODE",method);
        assertTrue(Files.size(output)>1024);
        assertEquals(sha,MediaObjectStore.sha256(source));
    }

    @Test void extractsByPresentationOrdinalAfterConcatenationClockOffset() throws Exception{
        Path source=temp.resolve("offset.mp4"),output=temp.resolve("offset-reel.mp4");
        var p=new ProcessBuilder("ffmpeg","-v","error","-nostdin","-f","lavfi","-i",
            "testsrc2=size=1920x1080:rate=30:duration=3","-f","lavfi","-i","sine=frequency=550:sample_rate=48000:duration=3.2",
            "-vf","settb=1/90000,setpts=N*3000+gte(N\\,15)*3000",
            "-c:v","libx264","-preset","ultrafast","-threads:v","2","-g","60","-pix_fmt","yuv420p",
            "-enc_time_base","1:90000","-fps_mode","passthrough","-video_track_timescale","90000",
            "-c:a","aac","-movflags","+faststart","-y",source.toString())
            .redirectErrorStream(true).redirectOutput(temp.resolve("offset-fixture.log").toFile()).start();
        assertTrue(p.waitFor(60,TimeUnit.SECONDS));
        assertEquals(0,p.exitValue(),Files.readString(temp.resolve("offset-fixture.log")));
        var info=DirectReelExtractor.probe(source,"v:0",temp.resolve("offset-probe.txt"),false);
        var window=DirectReelExtractor.frameWindow(source,info,35,80,90,temp);
        assertEquals(108000L,window.startPts());
        assertEquals(243000L,window.endPts());
        assertEquals("1.200000000",window.startSeconds());
        String sha=MediaObjectStore.sha256(source);
        assertEquals("TECHNICAL_ENCODE",DirectReelExtractor.extract(source,output,35,80,90));
        assertEquals(sha,MediaObjectStore.sha256(source));
        assertEquals("45",DirectReelExtractor.probe(output,"v:0",temp.resolve("offset-output.txt"),true).get("nb_read_frames"));
        // The old timestamp-only cut crosses the gap and decodes only 44 frames.
        Path old=temp.resolve("old.md5");
        DirectReelExtractor.run(java.util.List.of("ffmpeg","-hide_banner","-nostdin","-v","error","-xerror","-threads","2",
            "-ss",DirectReelExtractor.seconds(5),"-i",source.toString(),"-t",DirectReelExtractor.seconds(45),
            "-map","0:v:0","-an","-c:v","rawvideo","-threads:v","1","-fps_mode","passthrough",
            "-f","framemd5","-y",old.toString()),temp.resolve("old.log"),60);
        assertEquals(44,Files.readAllLines(old).stream().filter(line->!line.isBlank()&&!line.startsWith("#")).count());
        var seam=DirectReelExtractor.frameWindow(source,info,5,50,90,temp);
        assertFalse(seam.regular());
        assertEquals(15000L,seam.startPts());
        assertEquals(153000L,seam.endPts());
        Path seamOutput=temp.resolve("seam-reel.mp4");
        assertEquals("TECHNICAL_ENCODE",DirectReelExtractor.extract(source,seamOutput,5,50,90));
        assertEquals("45",DirectReelExtractor.probe(seamOutput,"v:0",temp.resolve("seam-output.txt"),true).get("nb_read_frames"));
        assertEquals(sha,MediaObjectStore.sha256(source));
    }
}
