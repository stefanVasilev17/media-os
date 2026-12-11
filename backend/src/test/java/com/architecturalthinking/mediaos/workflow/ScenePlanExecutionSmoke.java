package com.architecturalthinking.mediaos.workflow;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.*;
import javax.imageio.ImageIO;
import static com.architecturalthinking.mediaos.workflow.DeterministicScenePlanner.*;
import static com.architecturalthinking.mediaos.workflow.ScenePlanExecutionContract.*;

/** Synthetic unit inputs only; no real approvals, queue writes or renders. */
public final class ScenePlanExecutionSmoke {
    private static int passed;
    private static final String SHA="a".repeat(64),COMMIT="b".repeat(40);
    private static final UUID ID=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static void ok(String name,Runnable action){action.run();passed++;System.out.println("PASS "+name);}
    private static void reject(String name,Runnable action){try{action.run();}catch(IllegalArgumentException ex){passed++;System.out.println("PASS reject "+name);return;}throw new AssertionError("Accepted "+name);}
    private static void check(boolean value){if(!value)throw new AssertionError();}
    private static Request request(int cap,Boolean selection,Boolean cpu){return new Request(ID,SHA,COMMIT,SHA,cap,selection,cpu);}
    private static NodePlan node(String id,int x,int y){return new NodePlan(id,"ATPrimaryNode",BLOB,"Node",x,y,200,120,0,15);}
    private static Plan plan(List<NodePlan> nodes,List<FlowPlan> flows){return new Plan(90,nodes,flows,SHA);}
    private static FlowPlan flow(String id,int x,int y,int end,int endY,int start){return new FlowPlan(id,"ATFlowArrow",BLOB,x,y,end,endY,start,60);}
    private static byte[] png(int w,int h,int color)throws Exception{var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);image.setRGB(1,1,color);var out=new ByteArrayOutputStream();if(!ImageIO.write(image,"png",out))throw new AssertionError();return out.toByteArray();}
    public static void main(String[] args)throws Exception{
        ok("exact native release and consent",()->verifyConsent(request(90,true,true),"EP008",SHA,COMMIT,COMMIT,true,90));
        reject("disabled",()->verifyConsent(request(90,true,true),"EP008",SHA,COMMIT,COMMIT,false,90));
        reject("unverified release",()->verifyConsent(request(90,true,true),"EP008",SHA,COMMIT,"c".repeat(40),true,90));
        reject("stale preview",()->verifyConsent(request(90,true,true),"EP008","d".repeat(64),COMMIT,COMMIT,true,90));
        reject("CPU consent",()->verifyConsent(request(90,true,false),"EP008",SHA,COMMIT,COMMIT,true,90));
        reject("prototype consent",()->verifyConsent(request(90,false,true),"EP008",SHA,COMMIT,COMMIT,true,90));
        reject("insufficient cap",()->verifyConsent(request(89,true,true),"EP008",SHA,COMMIT,COMMIT,true,90));
        reject("oversized cap",()->verifyConsent(request(9001,true,true),"EP008",SHA,COMMIT,COMMIT,true,90));
        for(String ep:List.of("EP001","EP002","EP003","EP004","EP005","EP006","EP007","EP900","EP0008"))reject(ep,()->verifyConsent(request(90,true,true),ep,SHA,COMMIT,COMMIT,true,90));
        var a=node("source",400,300);var b=node("target",1300,300);var f=flow("link",500,360,1200,360,15);
        ok("plan geometry",()->verifyPlan(plan(List.of(a,b),List.of(f))));
        reject("duplicate node",()->verifyPlan(plan(List.of(a,a),List.of())));
        reject("angled route",()->verifyPlan(plan(List.of(a,node("target",1300,400)),List.of(flow("link",500,360,1200,460,15)))));
        reject("route starts before reveal",()->verifyPlan(plan(List.of(a,b),List.of(flow("link",500,360,1200,360,14)))));
        reject("wrong port",()->verifyPlan(plan(List.of(a,b),List.of(flow("link",501,360,1200,360,15)))));
        reject("route crosses other node",()->verifyPlan(plan(List.of(a,b,node("middle",850,300)),List.of(f))));
        reject("node overlap",()->verifyPlan(plan(List.of(a,node("target",430,300)),List.of())));
        reject("node outside canvas",()->verifyPlan(plan(List.of(node("outside",0,300)),List.of())));
        reject("unreviewed primitive",()->verifyPlan(plan(List.of(new NodePlan("a","ATPrimaryNode","0".repeat(40),"Node",400,300,200,120,0,15)),List.of())));
        reject("duplicate flow id",()->verifyPlan(plan(List.of(a,b),List.of(f,f))));
        reject("empty plan",()->verifyPlan(plan(List.of(),List.of())));
        ok("exact and ceil audio frames",()->{check(framesMatch(new BigDecimal("3.000"),90));check(framesMatch(new BigDecimal("2.999"),90));check(!framesMatch(new BigDecimal("2.999"),89));check(!framesMatch(new BigDecimal("300.001"),9001));});
        byte[] p1=png(640,360,1),p2=png(640,360,2),p3=png(640,360,3),square=png(640,640,4);
        var files=List.of(p1,p2,p3);var hashes=files.stream().map(ScenePlanExecutionContract::digest).toList();String selected=hashes.get(1);
        ok("three decoded 16:9 prototype byte identities",()->check(verifyPrototypes(List.of(p3,p1,p2),hashes,selected,selected).equals(hashes)));
        reject("missing candidate",()->verifyPrototypes(List.of(p1,p2),hashes,selected,selected));
        reject("duplicate candidate bytes",()->verifyPrototypes(List.of(p1,p2,p2),hashes,selected,selected));
        reject("different confirmed selection",()->verifyPrototypes(files,hashes,selected,hashes.getFirst()));
        reject("actual hash differs",()->verifyPrototypes(List.of(p1,p2,pngUnchecked()),hashes,selected,selected));
        reject("wrong aspect",()->verifyPrototypes(List.of(p1,p2,square),List.of(hashes.get(0),selected,digest(square)),selected,selected));
        reject("non PNG bytes",()->verifyPrototypes(List.of(p1,p2,new byte[100]),List.of(hashes.get(0),selected,digest(new byte[100])),selected,selected));
        System.out.println("SCENE_PLAN_EXECUTION_JAVA_PASS="+passed);
    }
    private static byte[] pngUnchecked(){try{return png(640,360,42);}catch(Exception ex){throw new AssertionError(ex);}}
}
