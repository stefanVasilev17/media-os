package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** Exact source and actual provider timing. Never use synthetic build cues for a Director render. */
public final class Ep0072Shot02Timing {
    public static final String COMPOSITION="EP0072-SHOT02-P1-C03-V1-VISUAL";
    public static final String PACKAGE=Ep0072Shot01Timing.PACKAGE;
    public static final String SOURCE_SHA=Ep0072Shot01Timing.SOURCE_SHA;
    public static final String NARRATION_SHA="f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664";
    public static final String VISUAL_CONTRACT="P1-C03-V1";
    public static final String DIRECTOR_APPROVED_RENDER="2c67e4b3-45e2-4fc5-a479-a233ba4005ec";
    public static final String DIRECTOR_APPROVED_VISUAL_COMMIT="6d05981aba95d94a7a4d7468763fdc578f796a04";
    public static final int DIRECTOR_APPROVED_FRAMES=1594;
    public static final String PREVIOUS_RENDER=Ep0072Shot01Timing.DIRECTOR_APPROVED_RENDER;
    public static final String PREVIOUS_COMMIT=Ep0072Shot01Timing.DIRECTOR_APPROVED_VISUAL_COMMIT;
    public static final int FPS=30,MIN_FRAMES=600,MAX_FRAMES=9000;
    public static final List<String> IDS=List.of("SHOT02-B01","SHOT02-B02","SHOT02-B03","SHOT02-B04","SHOT02-B05","SHOT02-B06","SHOT02-B07","SHOT02-B08");
    public static final List<String> ANCHORS=List.of("Your money is not sitting inside Visa.","the terminal sends the purchase to the merchant’s payment provider","The acquiring side forwards the request through Visa to your issuing bank.","The issuer normally decides whether to approve it.","Is this card genuine","A real card can still be declined.","not necessarily settled yet","at the tiny chip");
    public static final List<String> DETAIL_IDS=List.of("account","terminal","provider","acquiring","network","issuer","decision","connect","failure","questions","genuine","allow","declined","settlement","later","chip","rsa");
    static final List<String> DETAIL_TEXT=List.of("Your money is not sitting inside Visa.","the terminal sends the purchase","merchant’s payment provider","The acquiring side","through Visa","your issuing bank.","whether to approve it.","Visa connects these organizations.","a failure at one point in this journey","The word approved hides two very different questions.","Is this card genuine","should this purchase be allowed?","A real card can still be declined.","not necessarily settled yet","later financial processes.","at the tiny chip","RSA.");
    public static final List<Map<String,String>> DETAIL_ANCHORS=IntStream.range(0,DETAIL_IDS.size())
        .mapToObj(i->Map.of("beatId",DETAIL_IDS.get(i),"cueAnchor",DETAIL_TEXT.get(i))).toList();
    public record Timeline(int durationInFrames,Map<String,Integer> cueFrames){}
    private Ep0072Shot02Timing(){}
    private static int frame(double seconds){return BigDecimal.valueOf(seconds).multiply(BigDecimal.valueOf(FPS)).setScale(0,RoundingMode.CEILING).intValueExact();}
    private static int duration(BigDecimal measured){if(measured==null||measured.signum()<=0||measured.compareTo(BigDecimal.valueOf(300))>0)throw new IllegalArgumentException("MEASURED_DURATION_INVALID");
        int n=measured.multiply(BigDecimal.valueOf(FPS)).setScale(0,RoundingMode.CEILING).intValueExact();
        if(n<MIN_FRAMES||n>MAX_FRAMES)throw new IllegalArgumentException("MEASURED_FRAME_BOUND_INVALID");return n;}
    private static Map<String,Integer> aligned(BigDecimal measured,List<EpisodePackageCueTimingVerifier.CueTime> cues,List<String> ids,List<String> anchors,java.util.function.IntPredicate start){
        int frames=duration(measured);
        if(cues==null||cues.size()!=ids.size())throw new IllegalArgumentException("PROVIDER_CUE_COUNT");
        Map<String,Integer> result=new LinkedHashMap<>();double last=0;int previous=-1;
        for(int i=0;i<ids.size();i++){
            var c=cues.get(i);
            if(c==null||!ids.get(i).equals(c.beatId())||!anchors.get(i).equals(c.cueAnchor())||!Double.isFinite(c.startSeconds())||!Double.isFinite(c.endSeconds())||c.startSeconds()<last||c.endSeconds()<c.startSeconds()||c.endSeconds()>measured.doubleValue())
                throw new IllegalArgumentException("PROVIDER_CUE_IDENTITY_OR_BOUNDS");
            int f=frame(start.test(i)?c.startSeconds():c.endSeconds());
            if(f<=previous||f>=frames)throw new IllegalArgumentException("PROVIDER_CUE_FRAME_ORDER");
            result.put(ids.get(i),f);previous=f;last=c.endSeconds();
        }
        return Map.copyOf(result);
    }
    public static Timeline calculate(BigDecimal measured,List<EpisodePackageCueTimingVerifier.CueTime> cues){
        return new Timeline(duration(measured),aligned(measured,cues,IDS,ANCHORS,i->i==0||i==2||i==4||i==7));
    }
    public static Map<String,Integer> details(BigDecimal measured,List<EpisodePackageCueTimingVerifier.CueTime> cues,int frames){
        if(duration(measured)!=frames)throw new IllegalArgumentException("DETAIL_DURATION_MISMATCH");
        return aligned(measured,cues,DETAIL_IDS,DETAIL_TEXT,i->i==DETAIL_IDS.size()-1);
    }
    private static boolean ordered(List<String> ids,Map<String,Integer> m,int frames){
        if(m==null||m.size()!=ids.size())return false;
        int previous=-1;for(String id:ids){Integer f=m.get(id);if(f==null||f<=previous||f>=frames)return false;previous=f;}return true;
    }
    public static void validate(Map<String,Integer> c,Map<String,Integer> d,int frames){
        if(frames<MIN_FRAMES||frames>MAX_FRAMES||!ordered(IDS,c,frames)||!ordered(DETAIL_IDS,d,frames)
           ||d.get("account")<c.get(IDS.get(0))||!d.get("provider").equals(c.get(IDS.get(1)))||d.get("acquiring")<c.get(IDS.get(2))
           ||!d.get("decision").equals(c.get(IDS.get(3)))||d.get("questions")>c.get(IDS.get(4))||d.get("genuine")<c.get(IDS.get(4))
           ||!d.get("declined").equals(c.get(IDS.get(5)))||!d.get("settlement").equals(c.get(IDS.get(6)))||d.get("chip")<c.get(IDS.get(7))
           ||frames-c.get(IDS.get(7))<30||d.get("settlement")-d.get("declined")<60||d.get("chip")-d.get("settlement")<60||d.get("declined")-d.get("allow")<24)
            throw new IllegalArgumentException("EP0072_SHOT02_INVALID_PROVIDER_TIMELINE_OR_READABILITY");
    }
}
