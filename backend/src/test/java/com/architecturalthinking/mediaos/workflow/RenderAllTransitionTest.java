package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Real FFmpeg on two tiny real MP4s: only the last frame of the first and the first frame of the second count. */
class RenderAllTransitionTest {
    @TempDir Path folder;
    private Path clip(String name, String from, String to) throws Exception {
        Path out = folder.resolve(name);
        // 45 frames of one picture, then 45 of another.
        Ep004LosslessFilmAssembler.run(List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i", from + ":s=320x180:r=30:d=1.5",
            "-f", "lavfi", "-i", to + ":s=320x180:r=30:d=1.5", "-filter_complex", "[0:v][1:v]concat=n=2:v=1,format=yuv420p", "-c:v", "libx264", "-y", out.toString()),
            folder.resolve(name + ".log"), 60);
        return out;
    }
    @Test void comparesTheRealCutBetweenTwoShots() throws Exception {
        try { new ProcessBuilder("ffmpeg", "-version").start().waitFor(); } catch (IOException missing) { assumeTrue(false, "FFmpeg is not installed here."); }
        Path first = clip("first.mp4", "color=c=red", "color=c=blue"), follows = clip("follows.mp4", "color=c=blue", "color=c=red"),
            breaks = clip("breaks.mp4", "color=c=green", "color=c=blue");
        assertTrue(RenderAllTransition.psnr(first, follows, folder).compareTo(RenderAllTransition.MINIMUM) >= 0);
        assertTrue(RenderAllTransition.psnr(first, breaks, folder).compareTo(RenderAllTransition.MINIMUM) < 0);
    }
}
