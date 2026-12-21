package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Ep0072Shot03TimingTest {
    @Test void exactTimingAndPredecessorRegression() {
        assertDoesNotThrow(() -> Ep0072Shot03TimingSmoke.main(new String[0]));
    }

    @Test void approvedAudioMetadataMustMatchFormat() {
        assertTrue(Ep0072Shot03DirectorRenderService.supportedReviewAudio("audio/mpeg","mp3_44100_128"));
        assertTrue(Ep0072Shot03DirectorRenderService.supportedReviewAudio("audio/wav","wav_44100"));
        assertFalse(Ep0072Shot03DirectorRenderService.supportedReviewAudio("audio/mpeg","wav_44100"));
        assertFalse(Ep0072Shot03DirectorRenderService.supportedReviewAudio("audio/wav","mp3_44100_128"));
        assertFalse(Ep0072Shot03DirectorRenderService.supportedReviewAudio("audio/ogg","opus_48000"));
        assertFalse(Ep0072Shot03DirectorRenderService.supportedReviewAudio(null,null));
    }
}
