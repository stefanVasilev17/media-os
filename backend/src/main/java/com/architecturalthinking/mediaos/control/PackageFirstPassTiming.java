package com.architecturalthinking.mediaos.control;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Pure imported-package timing adapter. The caller must independently verify the approved
 * voice, exact source story, provider alignment and predecessor. This never grants admission. */
public final class PackageFirstPassTiming {
    private PackageFirstPassTiming() {}
    public record Anchor(String sourceId,String text) {}
    public record AlignedCue(String sourceId,String anchor,BigDecimal startSeconds,BigDecimal endSeconds) {}
    public record Beat(String sourceId,String beatId,String anchor,int startFrame,int endFrame) {}
    public record Timeline(int durationInFrames,int audioOffsetFrames,int audioFrames,List<Beat> beats) {
        public Timeline { beats=List.copyOf(beats); }
        /** Existing factory contract: endFrame is exclusive; source IDs remain in beats. */
        public List<Map<String,Object>> factoryCues(){
            return beats.stream().map(b->Map.<String,Object>of("beatId",b.beatId(),"anchor",b.anchor(),
                    "startFrame",b.startFrame(),"endFrame",b.endFrame())).toList();
        }
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("PACKAGE_FIRST_PASS_TIMING_INVALID");}
    private static int frame(BigDecimal seconds){
        return seconds.multiply(BigDecimal.valueOf(30)).setScale(0,RoundingMode.CEILING).intValueExact();
    }
    public static Timeline compile(BigDecimal measured,int leadFrames,List<Anchor> source,List<AlignedCue> aligned){
        require(measured!=null&&measured.signum()>0&&measured.compareTo(BigDecimal.valueOf(3600))<=0);
        require(leadFrames>=0&&leadFrames<=120&&source!=null&&aligned!=null&&source.size()==aligned.size()
                &&!source.isEmpty()&&source.size()<=40);
        int audioFrames=frame(measured),total=Math.addExact(leadFrames,audioFrames);
        require(total>=2&&total<=108000);
        var starts=new ArrayList<Integer>();var seen=new HashSet<String>();
        BigDecimal previousEnd=BigDecimal.ZERO;
        for(int i=0;i<source.size();i++){
            Anchor a=source.get(i);AlignedCue c=aligned.get(i);
            require(a!=null&&c!=null&&a.sourceId()!=null&&!a.sourceId().isBlank()&&a.sourceId().length()<=50&&a.sourceId().codePoints().noneMatch(Character::isISOControl)
                    &&seen.add(a.sourceId())&&a.text()!=null&&!a.text().isBlank()&&a.text().length()<=400
                    &&a.sourceId().equals(c.sourceId())&&a.text().equals(c.anchor())
                    &&c.startSeconds()!=null&&c.endSeconds()!=null&&c.startSeconds().compareTo(previousEnd)>=0
                    &&c.endSeconds().compareTo(c.startSeconds())>0&&c.endSeconds().compareTo(measured)<=0);
            int start=Math.addExact(leadFrames,frame(c.startSeconds()));
            require(start<total&&(starts.isEmpty()||start>starts.getLast()));
            starts.add(start);previousEnd=c.endSeconds();
        }
        var beats=new ArrayList<Beat>();
        for(int i=0;i<source.size();i++){
            Anchor a=source.get(i);
            beats.add(new Beat(a.sourceId(),"beat-"+(i+1),a.text(),starts.get(i),i+1<starts.size()?starts.get(i+1):total));
        }
        return new Timeline(total,leadFrames,audioFrames,beats);
    }
}
