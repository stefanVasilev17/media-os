package com.architecturalthinking.mediaos.workflow;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;
class Ep0072Shot04TimingTest {
 @Test void sixProviderCuesAndMeasuredDurationAreRequired(){
   var cues=new ArrayList<Ep0072Shot04Timing.Cue>();
   for(int i=0;i<6;i++)cues.add(new Ep0072Shot04Timing.Cue(Ep0072Shot04Timing.IDS.get(i),Ep0072Shot04Timing.ANCHORS.get(i),2+i*6,3+i*6));
   var t=Ep0072Shot04Timing.calculate(new BigDecimal("40.125"),cues);
   assertEquals(1258,t.durationInFrames());assertEquals(54,t.audioOffsetFrames());
   assertEquals(6,t.cueFrames().size());assertEquals(114,t.cueFrames().get("SHOT04-B01"));assertEquals(1014,t.cueFrames().get("SHOT04-B06"));
   assertThrows(IllegalArgumentException.class,()->Ep0072Shot04Timing.calculate(new BigDecimal("40.125"),cues.subList(0,5)));
   cues.set(2,new Ep0072Shot04Timing.Cue("SHOT04-B03","wrong anchor",14,15));
   assertThrows(IllegalArgumentException.class,()->Ep0072Shot04Timing.calculate(new BigDecimal("40.125"),cues));
 }
}
