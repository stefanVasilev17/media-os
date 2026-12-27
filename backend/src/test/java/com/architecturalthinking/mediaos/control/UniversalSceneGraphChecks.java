package com.architecturalthinking.mediaos.control;

import java.util.*;
import java.util.function.Predicate;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

/** Dependency-free checks, also invoked by the Maven regression test. */
public final class UniversalSceneGraphChecks {
    private static final Asset DB=new Asset("database@1","a".repeat(40));
    private static final Predicate<Asset> LIBRARY=DB::equals;
    private static int passed;
    private static UUID uuid(){return UUID.randomUUID();}
    private static Node node(String id,String kind,String parent,Asset asset,Map<String,Object> p){return new Node(id,kind,parent,asset,p);}
    private static Edit update(String id,Map<String,Object> p){return new Edit("update",id,null,p);}
    private static Edit add(Node n){return new Edit("add",n.id(),n,Map.of());}
    private static Edit remove(String id){return new Edit("remove",id,null,Map.of());}
    private static Scene edit(Scene s,Edit... changes){return apply(s,s.version(),uuid(),List.of(changes),LIBRARY);}
    private static void check(boolean value){if(!value)throw new AssertionError("Scene invariant failed");passed++;}
    private static void rejected(Runnable action){try{action.run();}catch(IllegalArgumentException ex){passed++;return;}throw new AssertionError("Invalid edit accepted");}
    private static Node get(Scene s,String id){return s.nodes().stream().filter(n->n.id().equals(id)).findFirst().orElseThrow();}
    public static int run(){
        passed=0;
        var group=node("architecture","group",null,null,Map.of("x",0));
        var card=node("card","container","architecture",null,Map.of("width",300,"height",120,"text","Proof","color","#123456"));
        var db=node("db","asset","architecture",DB,Map.of("x",800,"scale",1));
        var link=node("request","connector",null,null,Map.of("from","card","to","db","packet","request","speed",1));
        var camera=node("camera","camera",null,null,Map.of("zoom",1));
        var original=new Scene(uuid(),null,uuid(),"b".repeat(64),1593,Set.of("proof-cue"),List.of(group,card,db,link,camera));
        validate(original,LIBRARY);
        var v2=edit(original,update("card",Map.of("width",360,"color","#334488","secondaryColor","#7744AA")));
        check(v2.parentVersion().equals(original.version())&&get(original,"card").properties().get("width").equals(300));
        check(get(v2,"card").properties().get("width").equals(360)&&get(v2,"card").properties().get("text").equals("Proof"));
        check(get(v2,"db").equals(db)&&get(v2,"request").equals(link)&&get(v2,"camera").equals(camera));
        var replica=node("replica","asset","architecture",DB,Map.of("x",1100,"scale",1.2));
        var v3=edit(v2,add(replica),update("db",Map.of("x",900,"scale",1.2)),update("request",Map.of("speed",.5)),update("camera",Map.of("rotationY",.4)));
        check(v3.parentVersion().equals(v2.version())&&get(v3,"card").equals(get(v2,"card")));
        check(get(v3,"replica").asset().equals(DB)&&get(v3,"db").properties().get("scale").equals(1.2));
        check(get(v3,"request").properties().get("speed").equals(.5)&&get(v3,"camera").properties().get("rotationY").equals(.4));
        var motion=node("motion","animation",null,null,Map.of("target","db","property","x","cue","proof-cue","easing","easeInOut","keyframes",List.of(Map.of("frame",10,"value",900),Map.of("frame",70,"value",950))));
        var v4=edit(v3,add(motion),remove("replica"));
        check(v4.parentVersion().equals(v3.version())&&get(v4,"motion").equals(motion)&&v4.nodes().stream().noneMatch(n->n.id().equals("replica")));
        check(v4.frames()==original.frames()&&v4.voiceSha256().equals(original.voiceSha256())&&v4.cueIds().equals(original.cueIds())&&v4.shot().equals(original.shot()));
        rejected(()->apply(v4,v2.version(),uuid(),List.of(update("card",Map.of("width",400))),LIBRARY));
        rejected(()->edit(v4,update("card",Map.of("width",-1))));
        rejected(()->edit(v4,update("card",Map.of("script","alert(1)"))));
        rejected(()->edit(v4,update("card",Map.of("color","url(https://example.com)"))));
        rejected(()->edit(v4,update("card",Map.of("width",360))));
        rejected(()->edit(v4,remove("db")));
        rejected(()->edit(v4,remove("architecture")));
        rejected(()->edit(v4,remove("card"),add(card)));
        rejected(()->edit(v4,add(node("db","asset",null,DB,Map.of()))));
        rejected(()->edit(v4,add(node("forged","asset",null,new Asset("database@1","c".repeat(40)),Map.of()))));
        rejected(()->edit(v4,add(node("g1","group","g2",null,Map.of())),add(node("g2","group","g1",null,Map.of()))));
        rejected(()->edit(v4,update("motion",Map.of("cue","unknown-cue"))));
        rejected(()->edit(v4,update("motion",Map.of("keyframes",List.of(Map.of("frame",20,"value",1),Map.of("frame",10,"value",2))))));
        rejected(()->edit(v4,update("motion",Map.of("keyframes",List.of(Map.of("frame",20,"value",1),Map.of("frame",1593,"value",2))))));
        rejected(()->edit(v4,update("request",Map.of("to","card"))));
        rejected(()->edit(v4,add(node("secondCamera","camera",null,null,Map.of()))));
        rejected(()->edit(v4,update("motion",Map.of("property","zoom"))));
        var mutable=new LinkedHashMap<String,Object>();mutable.put("width",100);
        var isolated=node("isolated","container",null,null,mutable);mutable.put("width",200);
        check(isolated.properties().get("width").equals(100));
        var gradient=edit(v4,new Edit("update","card",null,Map.of("gradient",List.of("#112233","#445566")),Set.of("color","secondaryColor")));
        check(get(gradient,"card").properties().containsKey("gradient")&&!get(gradient,"card").properties().containsKey("color"));
        var solid=edit(gradient,new Edit("update","card",null,Map.of("color","#332255"),Set.of("gradient")));
        check(get(solid,"card").id().equals("card")&&get(solid,"card").properties().get("text").equals("Proof")&&get(solid,"db").equals(get(v4,"db")));
        check(get(gradient,"card").properties().containsKey("gradient")&&!get(solid,"card").properties().containsKey("gradient"));
        rejected(()->edit(solid,new Edit("update","card",null,Map.of("color","#332255"),Set.of("color"))));
        rejected(()->edit(solid,new Edit("update","card",null,Map.of(),Set.of("gradient"))));
        rejected(()->edit(solid,new Edit("update","request",null,Map.of(),Set.of("from"))));
        rejected(()->edit(solid,new Edit("remove","card",null,Map.of(),Set.of("color"))));
        return passed;
    }
    public static void main(String[] args){System.out.println("UNIVERSAL_SCENE_GRAPH_CHECKS_PASS="+run());}
}
