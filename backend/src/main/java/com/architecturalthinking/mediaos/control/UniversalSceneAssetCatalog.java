package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.Asset;

/** Immutable adapter allowlist; source/approval consistency is checked at the mandatory build gates. */
final class UniversalSceneAssetCatalog {
    private UniversalSceneAssetCatalog(){}
    record Profile(String id,String blobSha,String component,String status,int width,int height,int labelLimit,Set<String> properties){}
    static final Profile SEMANTIC_PILL=new Profile("ATSemanticPill@legacy-v1","f815c849d1b77c7cbe609f74a15b8104e88a2ffe",
        "ATSemanticPill","DIRECTOR_LOCKED_REUSE_ONLY",182,52,8,
        Set.of("x","y","width","height","scale","rotationZ","opacity","startFrame","endFrame","label","activity"));
    static final Profile PRIMARY_NODE=new Profile("ATPrimaryNode@legacy-v1","54203dca0680da3f80ccb10e9cf3868378192778",
        "ATPrimaryNode","DIRECTOR_LOCKED_REUSE_ONLY",828,688,18,SEMANTIC_PILL.properties());
    private static final List<Profile> APPROVED=List.of(SEMANTIC_PILL,PRIMARY_NODE);
    private static final Map<String,Profile> BY_ID=Map.of(SEMANTIC_PILL.id(),SEMANTIC_PILL,PRIMARY_NODE.id(),PRIMARY_NODE);
    static List<Profile> approvedProfiles(){return APPROVED;}
    static Profile resolve(Asset a){
        if(a==null||a.id()==null)return null;
        Profile p=BY_ID.get(a.id());return p!=null&&p.blobSha().equals(a.blobSha())?p:null;
    }
    static boolean approved(Asset a){return resolve(a)!=null;}
}
