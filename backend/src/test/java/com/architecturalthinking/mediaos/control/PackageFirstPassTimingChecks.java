package com.architecturalthinking.mediaos.control;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import static com.architecturalthinking.mediaos.control.PackageFirstPassTiming.*;

/** Standalone JDK gate; also invoked from the mandatory UniversalSceneGraphTest. */
final class PackageFirstPassTimingChecks {
    private static BigDecimal d(String x){return new BigDecimal(x);}
    private static void check(boolean ok){if(!ok)throw new AssertionError("Package timing check failed");}
    private static void reject(Runnable r){try{r.run();throw new AssertionError("Invalid timing admitted");}catch(IllegalArgumentException expected){}}
    static int run(){
        var source=List.of(new Anchor("SHOT05-B01","seventeen and twenty three"),
                new Anchor("SHOT05-B02","three hundred and ninety one"),
                new Anchor("SHOT05-B03","a two thousand and forty eight bit RSA modulus"),
                new Anchor("SHOT05-B04","six hundred and seventeen decimal digits"),
                new Anchor("SHOT05-B05","Recovering them would undermine the private key’s protection."));
        var starts=List.of("1.441","4.801","10.161","13.361","25.569");
        var ends=List.of("3.041","6.321","12.961","16.001","28.641");
        var cues=new ArrayList<AlignedCue>();
        for(int i=0;i<source.size();i++)cues.add(new AlignedCue(source.get(i).sourceId(),source.get(i).text(),d(starts.get(i)),d(ends.get(i))));
        Timeline t=compile(d("28.8"),54,source,cues);
        check(t.audioFrames()==864&&t.durationInFrames()==918&&t.audioOffsetFrames()==54);
        check(t.beats().stream().map(Beat::startFrame).toList().equals(List.of(98,199,359,455,822)));
        check(t.beats().stream().map(Beat::endFrame).toList().equals(List.of(199,359,455,822,918)));
        check(t.beats().stream().map(Beat::sourceId).toList().equals(source.stream().map(Anchor::sourceId).toList()));
        check(t.factoryCues().getFirst().equals(Map.of("beatId","beat-1","anchor",source.getFirst().text(),"startFrame",98,"endFrame",199)));
        check(compile(d("28.8"),0,source,cues).durationInFrames()==864);
        var other=List.of(new Anchor("SHOT12-B01","first words"));
        check(compile(d("5"),54,other,List.of(new AlignedCue("SHOT12-B01","first words",d("0"),d("2")))).beats().getFirst().startFrame()==54);
        reject(()->compile(d("0"),54,source,cues));
        reject(()->compile(d("28.8"),121,source,cues));
        reject(()->compile(d("28.8"),54,source,cues.subList(0,4)));
        var bad=new ArrayList<>(cues);bad.set(1,new AlignedCue("SHOT05-B02","wrong",d("4.801"),d("6.321")));
        reject(()->compile(d("28.8"),54,source,bad));
        bad.set(1,new AlignedCue(source.get(1).sourceId(),source.get(1).text(),d("3"),d("6.321")));
        reject(()->compile(d("28.8"),54,source,bad));
        bad.set(1,cues.get(1));bad.set(4,new AlignedCue(source.get(4).sourceId(),source.get(4).text(),d("25.569"),d("28.801")));
        reject(()->compile(d("28.8"),54,source,bad));
        var dup=List.of(new Anchor("cue","a"),new Anchor("cue","b"));
        reject(()->compile(d("2"),0,dup,List.of(new AlignedCue("cue","a",d("0"),d("0.2")),new AlignedCue("cue","b",d("1"),d("1.5")))));
        var shortSource=List.of(new Anchor("a","a"),new Anchor("b","b"));
        reject(()->compile(d("2"),0,shortSource,List.of(new AlignedCue("a","a",d("0.001"),d("0.002")),new AlignedCue("b","b",d("0.003"),d("0.004")))));
        return 15;
    }
    public static void main(String[] args){System.out.println("PackageFirstPassTimingChecks PASS "+run());}
}
