package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.Asset;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.Node;

/** Immutable adapter allowlist; source/approval consistency is checked at the mandatory build gates. */
final class UniversalSceneAssetCatalog {
    private UniversalSceneAssetCatalog(){}
    record Profile(String id,String blobSha,String component,String status,int width,int height,int labelLimit,boolean native3d,int portCount,Set<String> properties){}
    static final Profile SEMANTIC_PILL=new Profile("ATSemanticPill@legacy-v1","f815c849d1b77c7cbe609f74a15b8104e88a2ffe",
        "ATSemanticPill","DIRECTOR_LOCKED_REUSE_ONLY",182,52,8,false,0,
        Set.of("x","y","width","height","scale","rotationZ","opacity","startFrame","endFrame","label","activity"));
    static final Profile PRIMARY_NODE=new Profile("ATPrimaryNode@legacy-v1","54203dca0680da3f80ccb10e9cf3868378192778",
        "ATPrimaryNode","DIRECTOR_LOCKED_REUSE_ONLY",828,688,18,false,0,SEMANTIC_PILL.properties());
    private static final Set<String> NATIVE_PROPERTIES=Set.of("x","y","z","scale","rotationX","rotationY","rotationZ","startFrame","endFrame");
    static final Profile EP003_DATABASE=new Profile("ep003-user-database@source-v1","a599dccc2a46a155db2bd839d86b1dac9444fdb4",
        "Original EP003 Database","DIRECTOR_LOCKED_REUSE_ONLY",252,280,0,false,0,
        Set.of("x","y","width","height","scale","rotationZ","opacity","startFrame","endFrame"));
    private static final List<Profile> APPROVED=List.of(SEMANTIC_PILL,PRIMARY_NODE,EP003_DATABASE,
        new Profile("enterprise-server@4","9ecc88a98954d9442e7cba3fcac25bb71624ec92","Enterprise Server","DIRECTOR_LOCKED_REUSE_ONLY",0,0,0,true,2,NATIVE_PROPERTIES),
        new Profile("network-gateway@4","9ecc88a98954d9442e7cba3fcac25bb71624ec92","Network Gateway","DIRECTOR_LOCKED_REUSE_ONLY",0,0,0,true,2,NATIVE_PROPERTIES),
        new Profile("database@1","9ecc88a98954d9442e7cba3fcac25bb71624ec92","Database","DIRECTOR_LOCKED_REUSE_ONLY",0,0,0,true,2,NATIVE_PROPERTIES),
        new Profile("payment-card@1","9ecc88a98954d9442e7cba3fcac25bb71624ec92","Payment Card","DIRECTOR_LOCKED_REUSE_ONLY",0,0,0,true,0,NATIVE_PROPERTIES),
        new Profile("payment-terminal@1","9ecc88a98954d9442e7cba3fcac25bb71624ec92","Payment Terminal","DIRECTOR_LOCKED_REUSE_ONLY",0,0,0,true,2,NATIVE_PROPERTIES),
        new Profile("credential-vault@1","9ecc88a98954d9442e7cba3fcac25bb71624ec92","Credential Vault","DIRECTOR_LOCKED_REUSE_ONLY",0,0,0,true,2,NATIVE_PROPERTIES));
    private static final Map<String,Profile> BY_ID=APPROVED.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Profile::id,p->p));
    static Set<String> properties(Node n){
        Profile p=resolve(n.asset());return p==null?Set.of():p.properties();
    }
    static List<Profile> approvedProfiles(){return APPROVED;}
    static Profile resolve(Asset a){
        if(a==null||a.id()==null)return null;
        Profile p=BY_ID.get(a.id());return p!=null&&p.blobSha().equals(a.blobSha())?p:null;
    }
    static boolean approved(Asset a){return resolve(a)!=null;}
}
