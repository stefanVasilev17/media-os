package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FullFilmSubtitleExportTest {
    private static String alignment(String text) {
        var root=new ObjectMapper().createObjectNode();
        var alignment=root.putObject("alignment");
        var chars=alignment.putArray("characters");
        var starts=alignment.putArray("character_start_times_seconds");
        var ends=alignment.putArray("character_end_times_seconds");
        for (int i=0;i<text.length();i++) {
            chars.add(text.substring(i,i+1)); starts.add(i*0.1); ends.add((i+1)*0.1);
        }
        return root.toString();
    }
    @Test void offsetsAreBasedOnLockedFramesAndOriginalTake() {
        var first=new FullFilmSubtitleExport.Shot("Hello.",alignment("Hello."),BigDecimal.ONE,60,0);
        var second=new FullFilmSubtitleExport.Shot("World!",alignment("World!"),BigDecimal.ONE,90,30);
        String srt=FullFilmSubtitleExport.srt(List.of(first,second));
        assertEquals("1\n00:00:00,000 --> 00:00:00,600\nHello.\n\n2\n00:00:03,000 --> 00:00:03,600\nWorld!\n\n",srt);
    }
    @Test void rejectsDifferentOrMissingAlignment() {
        assertThrows(IllegalArgumentException.class,()->FullFilmSubtitleExport.srt(List.of(
            new FullFilmSubtitleExport.Shot("Wrong",alignment("Right"),BigDecimal.ONE,60,0))));
        assertThrows(IllegalArgumentException.class,()->FullFilmSubtitleExport.srt(List.of(
            new FullFilmSubtitleExport.Shot("Hello",null,BigDecimal.ONE,60,0))));
    }
    @Test void rejectsVoiceThatCannotFitLockedShot() {
        assertThrows(IllegalArgumentException.class,()->FullFilmSubtitleExport.srt(List.of(
            new FullFilmSubtitleExport.Shot("Hello",alignment("Hello"),BigDecimal.TEN,60,0))));
    }
}
