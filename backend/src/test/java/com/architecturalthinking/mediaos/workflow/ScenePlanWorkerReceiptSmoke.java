package com.architecturalthinking.mediaos.workflow;

import java.math.BigDecimal;
import java.util.UUID;
import static com.architecturalthinking.mediaos.workflow.ScenePlanWorkerReceipt.*;

/** Synthetic evidence only; verifies the Java-side callback contract. */
public final class ScenePlanWorkerReceiptSmoke {
    private static final UUID ID=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final String COMMIT="a".repeat(40), PLAN="b".repeat(64), AUDIO="c".repeat(64), VIDEO="d".repeat(64);
    private static int passed;
    private static BigDecimal d(String x){return new BigDecimal(x);}
    private static Expected expected(){return new Expected(ID,COMMIT,PLAN,AUDIO,VIDEO,1024,90,d("3.000"));}
    private static Evidence receipt(String commit,String plan,String audio,String video,long bytes,int frames,String fps,String codec,int rate,String vStart,String aStart,String vSeconds,String aSeconds){
        return new Evidence("SCENE_PLAN_NATIVE_PROBE_V1",ID,commit,plan,audio,video,bytes,frames,1920,1080,fps,"h264",codec,rate,d(vStart),d(aStart),d(vSeconds),d(aSeconds));
    }
    private static Evidence normal(){return receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0.000000","0","3.0","3.0");}
    private static void ok(String name,Runnable r){r.run();passed++;System.out.println("PASS "+name);}
    private static void reject(String name,Runnable r){try{r.run();}catch(IllegalArgumentException ex){passed++;System.out.println("PASS reject "+name);return;}throw new AssertionError("Accepted "+name);}
    public static void main(String[] args){
        ok("exact authenticated receipt envelope",()->verify(expected(),normal()));
        reject("missing receipt",()->verify(expected(),null));
        reject("different render",()->verify(new Expected(UUID.randomUUID(),COMMIT,PLAN,AUDIO,VIDEO,1024,90,d("3")),normal()));
        reject("wrong source",()->verify(expected(),receipt("f".repeat(40),PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0","0","3","3")));
        reject("wrong wire digest",()->verify(expected(),receipt(COMMIT,VIDEO,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0","0","3","3")));
        reject("wrong approved audio",()->verify(expected(),receipt(COMMIT,PLAN,VIDEO,VIDEO,1024,90,"30/1","aac",48000,"0","0","3","3")));
        reject("wrong video digest",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,PLAN,1024,90,"30/1","aac",48000,"0","0","3","3")));
        reject("wrong bytes",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1025,90,"30/1","aac",48000,"0","0","3","3")));
        reject("dropped frame",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,89,"30/1","aac",48000,"0","0","3","3")));
        reject("wrong fps",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"25/1","aac",48000,"0","0","3","3")));
        reject("wrong codec",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","opus",48000,"0","0","3","3")));
        reject("wrong sample rate",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",44100,"0","0","3","3")));
        reject("late video start",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0.003","0","3","3")));
        reject("late audio start",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0","0.026","3","3")));
        reject("short video",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0","0","2.99","3")));
        reject("short audio",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0","0","3","2.90")));
        ok("allowed bounded audio encoder difference",()->verify(expected(),receipt(COMMIT,PLAN,AUDIO,VIDEO,1024,90,"30/1","aac",48000,"0","0","3","3.04")));
        var proof=new ScenePlanDirectorReviewPolicy.Proof(null,PLAN,VIDEO,AUDIO);
        ok("recorded receipt matches review plan fingerprint",()->verifyReviewBinding(PLAN,VIDEO,proof));
        reject("wire hash cannot replace deterministic plan fingerprint",()->verifyReviewBinding(AUDIO,VIDEO,proof));
        reject("another valid hash cannot replace persisted receipt",()->verifyReviewBinding(PLAN,AUDIO,proof));
        reject("missing server proof",()->verifyReviewBinding(PLAN,VIDEO,null));
        System.out.println("SCENE_PLAN_WORKER_RECEIPT_PASS="+passed);
    }
}
