package com.architecturalthinking.mediaos.workflow;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;

/** First-SHOT execution contract. Inputs to the plan must originate on the server. */
public final class ScenePlanExecutionContract {
    public static final String COMPOSITION="AT-FACTORY-SCENE-PLAN";
    public static final String CAPABILITY="AT-SCENE-PLAN-V1";
    public static final String REFERENCE="24f537d7eab6f819261edb649c41a93d2ce7c844";
    public static final String BLOB="54203dca0680da3f80ccb10e9cf3868378192778";
    public static final int MAX_FRAMES=9000;
    public static final int MAX_PROTOTYPE_BYTES=5*1024*1024;
    private ScenePlanExecutionContract() {}
    public record Request(UUID requestId,String expectedPreviewSha256,String expectedSourceCommit,
                          String selectedPrototypeSha256,int maximumFrames,Boolean confirmPrototypeSelection,
                          Boolean confirmCpuRender) {}
    public static void verifyConsent(Request r,String episode,String previewSha,String commit,String verifiedCommit,boolean enabled,int frames) {
        require(enabled && commit!=null && commit.matches("[a-f0-9]{40}") && commit.equals(verifiedCommit),"NATIVE_RELEASE_NOT_ENABLED");
        require(SceneProductionPreflight.eligible(episode),"PROTECTED_OR_SYNTHETIC_EPISODE");
        require(r!=null && r.requestId()!=null && Boolean.TRUE.equals(r.confirmPrototypeSelection())
                && Boolean.TRUE.equals(r.confirmCpuRender()),"EXPLICIT_DIRECTOR_CONSENT_REQUIRED");
        require(SceneSpecIntake.sha(previewSha)&&previewSha.equals(r.expectedPreviewSha256())
                && commit.equals(r.expectedSourceCommit())&&SceneSpecIntake.sha(r.selectedPrototypeSha256()),"STALE_PREVIEW_OR_RELEASE");
        require(frames>0&&frames<=MAX_FRAMES&&r.maximumFrames()>=frames&&r.maximumFrames()<=MAX_FRAMES,"FRAME_BUDGET_EXCEEDED");
    }
    public static void verifyPlan(Plan p) {
        require(p!=null&&SceneSpecIntake.sha(p.fingerprint())&&p.durationInFrames()>0&&p.durationInFrames()<=MAX_FRAMES,"INVALID_PLAN");
        require(p.nodes()!=null&&!p.nodes().isEmpty()&&p.nodes().size()<=20&&p.flows()!=null&&p.flows().size()<=40,"PLAN_SIZE");
        Set<String> ids=new HashSet<>();
        for(NodePlan n:p.nodes()) {
            require(n!=null&&id(n.id())&&ids.add(n.id())&&"ATPrimaryNode".equals(n.component())&&BLOB.equals(n.blob()),"INVALID_NODE_COMPONENT");
            require(n.label()!=null&&!n.label().isBlank()&&n.label().length()<=40&&n.label().chars().noneMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT),"INVALID_LABEL");
            require(n.width()>=160&&n.width()<=900&&n.height()>=120&&n.height()<=800&&n.centerX()>=0&&n.centerX()<=1920&&n.top()>=0&&n.top()<=1080&&2L*n.centerX()>=n.width()&&2L*(1920-n.centerX())>=n.width()&&(long)n.top()+n.height()<=1080,"NODE_OUTSIDE_CANVAS");
            window(n.revealStart(),n.revealEnd(),p.durationInFrames());
        }
        for(int i=0;i<p.nodes().size();i++)for(int j=i+1;j<p.nodes().size();j++){
            var a=p.nodes().get(i);var b=p.nodes().get(j);
            require(!(Math.abs(2L*(a.centerX()-b.centerX()))<(long)a.width()+b.width()&&a.top()<b.top()+b.height()&&b.top()<a.top()+a.height()),"NODE_OVERLAP");
        }
        for(FlowPlan f:p.flows()){
            require(f!=null&&id(f.id())&&ids.add(f.id())&&"ATFlowArrow".equals(f.component())&&BLOB.equals(f.blob()),"INVALID_FLOW_COMPONENT");
            require(f.startX()>=0&&f.endX()<=1920&&f.startX()<f.endX()&&f.startY()==f.endY()&&f.startY()>=0&&f.startY()<=1080,"UNSUPPORTED_ROUTE");
            window(f.startFrame(),f.endFrame(),p.durationInFrames());
            var from=p.nodes().stream().filter(n->n.centerX()+(n.width()+1)/2==f.startX()&&n.top()+n.height()/2==f.startY()).toList();
            var to=p.nodes().stream().filter(n->n.centerX()-(n.width()+1)/2==f.endX()&&n.top()+n.height()/2==f.endY()).toList();
            require(from.size()==1&&to.size()==1&&!from.getFirst().equals(to.getFirst()),"FLOW_PORT_MISMATCH");
            require(f.startFrame()>=from.getFirst().revealEnd()&&f.startFrame()>=to.getFirst().revealEnd(),"FLOW_BEFORE_REVEAL");
            for(var n:p.nodes())if(!n.equals(from.getFirst())&&!n.equals(to.getFirst()))
                require(!(f.startY()>=n.top()&&f.startY()<=n.top()+n.height()&&2L*f.startX()<2L*n.centerX()+n.width()&&2L*f.endX()>2L*n.centerX()-n.width()),"ROUTE_CROSSES_NODE");
        }
    }
    /** Strict compact V2 wire plan. This verifies shape and continuity, not LOCK ownership
     * or actual decoded pixels; admission must independently verify the predecessor receipt. */
    public static void verifyContinuedPlan(ContinuedPlan wire){
        require(wire!=null&&CONTINUITY_SCOPE.equals(wire.scope())&&SceneProductionPreflight.eligible(wire.episodeKey())
                &&wire.shotKey()!=null&&wire.shotKey().matches("SHOT(0[2-9]|[1-3][0-9]|40)")
                &&wire.predecessor()!=null,"INVALID_CONTINUED_PLAN_SCOPE");
        Predecessor prior=wire.predecessor();Plan previous=prior.plan(),next=wire.plan();
        int ordinal=Integer.parseInt(wire.shotKey().substring(4));
        require(String.format(Locale.ROOT,"SHOT%02d",ordinal-1).equals(prior.shotKey())
                &&DeterministicScenePlanner.predecessorStateSha256(prior).equals(wire.predecessorStateSha256()),"PREDECESSOR_STATE_MISMATCH");
        verifyPlan(next);
        require(next.durationInFrames()>=3 && (long)prior.phaseOffset()+previous.durationInFrames()-1
                +next.durationInFrames()+ordinal-1<=180000,"CONTINUITY_FRAME_BUDGET");
        require(next.nodes().size()>=previous.nodes().size()&&next.flows().size()>=previous.flows().size(),"PREDECESSOR_ELEMENT_REMOVED");
        for(int i=0;i<previous.nodes().size();i++){
            var a=previous.nodes().get(i);var b=next.nodes().get(i);
            require(new NodePlan(a.id(),a.component(),a.blob(),a.label(),a.centerX(),a.top(),a.width(),a.height(),0,1).equals(b),"PREDECESSOR_NODE_MISMATCH");
        }
        for(int i=0;i<previous.flows().size();i++){
            var a=previous.flows().get(i);var b=next.flows().get(i);
            require(new FlowPlan(a.id(),a.component(),a.blob(),a.startX(),a.startY(),a.endX(),a.endY(),1,2).equals(b),"PREDECESSOR_FLOW_MISMATCH");
        }
        require(next.nodes().subList(previous.nodes().size(),next.nodes().size()).stream().noneMatch(n->n.revealStart()==0)
                &&next.flows().subList(previous.flows().size(),next.flows().size()).stream().noneMatch(f->f.startFrame()==0),"NEW_ELEMENT_AT_SEAM");
    }
    public static List<String> verifyPrototypes(List<byte[]> files,List<String> expected,String selected,String confirmed) {
        require(files!=null&&files.size()==3&&expected!=null&&expected.size()==3&&new HashSet<>(expected).size()==3&&expected.stream().allMatch(SceneSpecIntake::sha)&&expected.contains(selected)&&Objects.equals(selected,confirmed),"PROTOTYPE_SELECTION_MISMATCH");
        List<String> actual=new ArrayList<>();
        for(byte[] bytes:files){
            require(bytes!=null&&bytes.length>=24&&bytes.length<=MAX_PROTOTYPE_BYTES,"PROTOTYPE_SIZE");
            try(var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))){
                var readers=ImageIO.getImageReaders(in);require(readers.hasNext(),"INVALID_PROTOTYPE_PNG");
                var reader=readers.next();
                try{
                    require("png".equalsIgnoreCase(reader.getFormatName()),"PNG_REQUIRED");
                    reader.setInput(in,true,true);
                    int w=reader.getWidth(0),h=reader.getHeight(0);
                    require(w>=640&&w<=4096&&h>=360&&h<=2304&&9L*w==16L*h,"PROTOTYPE_ASPECT_OR_SIZE");
                    BufferedImage decoded=reader.read(0);require(decoded!=null&&decoded.getWidth()==w&&decoded.getHeight()==h,"PROTOTYPE_DECODE_FAILED");
                }finally{reader.dispose();}
            }catch(IOException ex){throw new IllegalArgumentException("PROTOTYPE_DECODE_FAILED",ex);}
            actual.add(digest(bytes));
        }
        require(new HashSet<>(actual).size()==3&&new HashSet<>(actual).equals(new HashSet<>(expected)),"PROTOTYPE_BYTES_MISMATCH");
        return List.copyOf(expected);
    }
    public static boolean framesMatch(BigDecimal seconds,int frames){return seconds!=null&&seconds.signum()>0&&seconds.compareTo(BigDecimal.valueOf(MAX_FRAMES).divide(BigDecimal.valueOf(30)))<=0&&seconds.multiply(BigDecimal.valueOf(30)).setScale(0,RoundingMode.CEILING).intValueExact()==frames;}
    public static String digest(byte[] bytes){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}}
    private static boolean id(String s){return s!=null&&s.matches("[A-Za-z][A-Za-z0-9_-]{0,49}");}
    private static void window(int s,int e,int total){require(s>=0&&s<e&&e<=total,"INVALID_FRAME_WINDOW");}
    private static void require(boolean valid,String message){if(!valid)throw new IllegalArgumentException(message);}
}
