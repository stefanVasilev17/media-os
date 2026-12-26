package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

final class UniversalSceneEditPolicyChecks {
    private static int passed;
    private static Node n(String id,String kind,String parent,Map<String,Object> p){return new Node(id,kind,parent,null,p);}
    private static Scene g(Node... nodes){return new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of("cue1"),List.of(nodes));}
    private static void ok(Scene scene){UniversalSceneEditPolicy.requireSupported(scene);passed++;}
    private static void reject(Scene scene){
        try{UniversalSceneEditPolicy.requireSupported(scene);}catch(IllegalArgumentException ex){passed++;return;}
        throw new AssertionError("Unsupported graph accepted");
    }
    static int run(){
        passed=0;
        Node group=n("g","group",null,Map.of("x",100,"scale",2));
        Node a=n("a","container","g",Map.of("text","Gateway","color","#224466","width",200));
        Node b=n("b","text",null,Map.of("text","Database","x",700));
        ok(g(group,a,b,n("c","connector",null,Map.of("from","a","to","b","packet","request","speed",1))));
        ok(g(group,a,b,n("cam","camera",null,Map.of("rotationX",.2,"rotationY",.3,"zoom",1.1))));
        ok(g(group,a,n("motion","animation",null,Map.of("target","a","property","x","keyframes",List.of(Map.of("frame",1,"value",2),Map.of("frame",10,"value",30))))));
        reject(g(n("c","container",null,Map.of("roughness",.5))));
        reject(g(n("c","container",null,Map.of("color","#224466","gradient",List.of("#112233","#445566")))));
        reject(g(group,a,b,n("c","connector",null,Map.of("from","g","to","b"))));
        reject(g(aWithoutParent(),b,n("c","connector",null,Map.of("from","a","to","b","speed",2))));
        reject(g(n("cam","camera",null,Map.of("rotationX",2))));
        reject(g(n("g","group",null,Map.of("scale",20)),n("a","container","g",Map.of("scale",20))));
        reject(g(new Node("x","asset",null,new Asset("database@1","a".repeat(40)),Map.of())));
        reject(g(aWithoutParent(),n("motion","animation",null,Map.of("target","a","property","x","cue","cue1","keyframes",List.of(Map.of("frame",1,"value",2),Map.of("frame",10,"value",30))))));
        reject(g(aWithoutParent(),n("motion","animation",null,Map.of("target","a","property","scale","endFrame",5,"keyframes",List.of(Map.of("frame",1,"value",1),Map.of("frame",10,"value",2))))));
        var deep=new ArrayList<Node>();for(int i=0;i<18;i++)deep.add(n("g"+i,"group",i==0?null:"g"+(i-1),Map.of()));
        reject(g(deep.toArray(Node[]::new)));
        return passed;
    }
    private static Node aWithoutParent(){return n("a","container",null,Map.of("text","Gateway"));}
    public static void main(String[] args){System.out.println("UniversalSceneEditPolicyChecks PASS "+run());}
}
