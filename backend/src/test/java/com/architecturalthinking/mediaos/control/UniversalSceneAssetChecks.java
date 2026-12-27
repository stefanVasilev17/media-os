package com.architecturalthinking.mediaos.control;
import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.*;

final class UniversalSceneAssetChecks {
    static int run(){
        var profile=UniversalSceneAssetCatalog.SEMANTIC_PILL;
        var pin=new Asset(profile.id(),profile.blobSha());
        var base=Map.<String,Object>of("x",600,"y",300,"label","Active","activity",.6);
        int passed=0;
        UniversalSceneEditPolicy.requireSupported(scene(pin,base));passed++;
        for(var bad:List.<Map<String,Object>>of(Map.of("label","Too long label"),Map.of("activity",1.1),Map.of("color","#ff0000"),Map.of("rotationX",.5))){
            var props=new HashMap<>(base);props.putAll(bad);reject(scene(pin,props));passed++;
        }
        reject(scene(new Asset(profile.id(),"c".repeat(40)),base));passed++;
        reject(scene(new Asset("ep003-user-database@source-v1","c".repeat(40)),base));passed++;
        reject(scene(pin,Map.of("x",200)));passed++;
        var primary=UniversalSceneAssetCatalog.PRIMARY_NODE;
        var primaryPin=new Asset(primary.id(),primary.blobSha());
        UniversalSceneEditPolicy.requireSupported(scene(primaryPin,Map.of("label","Application server","width",400,"height",330)));passed++;
        reject(scene(primaryPin,Map.of("label","This label is definitely too long")));passed++;
        reject(scene(new Asset(primary.id(),"c".repeat(40)),Map.of("label","Server")));passed++;
        var db=UniversalSceneAssetCatalog.EP003_DATABASE;
        UniversalSceneEditPolicy.requireSupported(scene(new Asset(db.id(),db.blobSha()),Map.of("x",960,"y",540,"width",252,"height",280)));passed++;
        reject(scene(new Asset(db.id(),db.blobSha()),Map.of("label","fake")));passed++;
        for(var model:UniversalSceneAssetCatalog.approvedProfiles())if(model.native3d()){
            var asset=new Asset(model.id(),model.blobSha());
            UniversalSceneEditPolicy.requireSupported(scene(asset,Map.of("x",400,"y",300,"z",20,"scale",1.2,"rotationX",.2)));passed++;
            reject(scene(asset,Map.of("z",1001)));passed++;
            reject(scene(asset,Map.of("opacity",.5)));passed++;
            reject(scene(asset,Map.of("width",400)));passed++;
            reject(scene(asset,Map.of("metalness",.5)));passed++;
            reject(scene(new Asset(model.id(),"c".repeat(40)),Map.of()));passed++;
        }
        return passed;
    }
    static Scene scene(Asset a,Map<String,Object> p){return new Scene(UUID.randomUUID(),null,UUID.randomUUID(),"a".repeat(64),100,Set.of(),List.of(new Node("pill","asset",null,a,p)));}
    static void reject(Scene s){try{UniversalSceneEditPolicy.requireSupported(s);}catch(IllegalArgumentException ex){return;}throw new AssertionError("Invalid asset admitted");}
    public static void main(String[] args){System.out.println("UniversalSceneAssetChecks PASS "+run());}
}
