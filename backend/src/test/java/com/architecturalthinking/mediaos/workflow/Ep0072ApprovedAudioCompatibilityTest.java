package com.architecturalthinking.mediaos.workflow;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Ep0072ApprovedAudioCompatibilityTest {
    @Test
    void acceptsOnlyMatchingSupportedSourceMetadata() {
        assertTrue(Ep0072Shot01DirectorRenderService.supportedReviewAudio("audio/mpeg","mp3_44100_128"));
        assertTrue(Ep0072Shot01DirectorRenderService.supportedReviewAudio("audio/wav","wav_44100"));
        assertFalse(Ep0072Shot01DirectorRenderService.supportedReviewAudio("audio/mpeg","wav_44100"));
        assertFalse(Ep0072Shot01DirectorRenderService.supportedReviewAudio("audio/wav","mp3_44100_128"));
        assertFalse(Ep0072Shot01DirectorRenderService.supportedReviewAudio("audio/ogg","opus_48000"));
        assertFalse(Ep0072Shot01DirectorRenderService.supportedReviewAudio("audio/mpeg",null));
        assertFalse(Ep0072Shot01DirectorRenderService.supportedReviewAudio(null,"mp3_44100_128"));
    }
}
