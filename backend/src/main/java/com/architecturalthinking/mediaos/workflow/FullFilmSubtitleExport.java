package com.architecturalthinking.mediaos.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class FullFilmSubtitleExport {
    private static final int FPS = 30;
    record Shot(String narration,String alignment,BigDecimal duration,int frames,int leadFrames) {}
    private record Caption(String text,long start,long end) {}

    private FullFilmSubtitleExport() {}

    static String srt(List<Shot> shots) {
        if (shots == null || shots.isEmpty() || shots.size()>40)
            throw new IllegalArgumentException("No valid locked SHOT sequence");
        var verifier = new EpisodePackageCueTimingVerifier(new ObjectMapper());
        List<Caption> captions = new ArrayList<>();
        long offsetFrames=0;
        for (Shot shot : shots) {
            if (shot.frames()<=0 || shot.leadFrames()<0 || shot.leadFrames()>=shot.frames()
                    || shot.duration()==null || shot.duration().signum()<=0
                    || shot.duration().doubleValue()>(shot.frames()-shot.leadFrames())/(double)FPS)
                throw new IllegalArgumentException("Approved audio does not fit its locked SHOT");
            var words=verifier.subtitleWords(shot.narration(),shot.alignment(),shot.duration());
            double offset=(offsetFrames+shot.leadFrames())/(double)FPS;
            StringBuilder line=new StringBuilder();
            double start=0,end=0;
            for (var word:words) {
                if (!line.isEmpty() && (line.length()+1+word.text().length()>74
                        || word.endSeconds()-start>4.5 || word.startSeconds()-end>0.65)) {
                    captions.add(new Caption(wrap(line.toString()),millis(offset+start),millis(offset+end)));
                    line.setLength(0);
                }
                if (line.isEmpty()) start=word.startSeconds();
                else line.append(' ');
                line.append(word.text());
                end=word.endSeconds();
            }
            if (!line.isEmpty()) captions.add(new Caption(wrap(line.toString()),millis(offset+start),millis(offset+end)));
            offsetFrames+=shot.frames();
            if(offsetFrames>180000)throw new IllegalArgumentException("Film exceeds supported duration");
        }
        StringBuilder out=new StringBuilder();
        long previousEnd=0;
        for (int i=0;i<captions.size();i++) {
            Caption c=captions.get(i);
            long start=c.start(), end=c.end();
            if (i+1<captions.size())end=Math.min(end,captions.get(i+1).start());
            if(start<previousEnd || end<=start || end>millis(offsetFrames/(double)FPS))
                throw new IllegalArgumentException("Invalid or overlapping saved caption timings");
            out.append(i+1).append('\n').append(timestamp(start)).append(" --> ")
                .append(timestamp(end)).append('\n').append(c.text()).append("\n\n");
            previousEnd=end;
        }
        if(out.isEmpty())throw new IllegalArgumentException("No aligned spoken captions");
        return out.toString();
    }

    private static long millis(double seconds) { return Math.round(seconds*1000); }
    private static String timestamp(long ms) {
        return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,ms/60000%60,ms/1000%60,ms%1000);
    }
    private static String wrap(String text) {
        if(text.length()<=42)return text;
        int split=text.lastIndexOf(' ',42);
        if(split<1)split=text.indexOf(' ',42);
        return split<1?text:text.substring(0,split)+"\n"+text.substring(split+1);
    }
}
