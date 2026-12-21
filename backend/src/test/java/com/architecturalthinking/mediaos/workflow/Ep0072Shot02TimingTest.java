package com.architecturalthinking.mediaos.workflow;
import org.junit.jupiter.api.Test;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class Ep0072Shot02TimingTest {
 private static Map<String,Integer> map(List<String> keys,int... frames){Map<String,Integer> m=new LinkedHashMap<>();for(int i=0;i<keys.size();i++)m.put(keys.get(i),frames[i]);return m;}
 @Test void syntheticFixtureChecksExactCueAndDetailOrder(){
  var c=map(Ep0072Shot02Timing.IDS,0,320,350,760,1105,1320,1530,1620);
  var d=map(Ep0072Shot02Timing.DETAIL_IDS,90,200,320,400,480,590,760,830,910,1080,1130,1220,1320,1530,1570,1650,1800);
  assertDoesNotThrow(()->Ep0072Shot02Timing.validate(c,d,1830));
  d.put("issuer",760);assertThrows(IllegalArgumentException.class,()->Ep0072Shot02Timing.validate(c,d,1830));
 }
 @Test void exactNarrationAndProtectedPredecessor(){
  assertEquals("f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4",Ep0072Shot02Timing.PREVIOUS_RENDER);
  assertEquals("f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664",Ep0072Shot02Timing.NARRATION_SHA);
  assertEquals(8,Ep0072Shot02Timing.ANCHORS.size());
 }
}
