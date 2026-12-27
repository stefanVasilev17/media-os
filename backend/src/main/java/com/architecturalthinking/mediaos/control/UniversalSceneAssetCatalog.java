package com.architecturalthinking.mediaos.control;

import java.util.*;
import static com.architecturalthinking.mediaos.control.UniversalSceneGraph.Asset;

/** Immutable adapter allowlist; source/approval consistency is checked at the mandatory build gates. */
final class UniversalSceneAssetCatalog {
    private UniversalSceneAssetCatalog(){}
    record Profile(String id,String blobSha,String component,String status,int width,int height,Set<String> properties){}
    static final Profile SEMANTIC_PILL=new Profile("ATSemanticPill@legacy-v1","f815c849d1b77c7cbe609f74a15b8104e88a2ffe",
        "ATSemanticPill","DIRECTOR_LOCKED_REUSE_ONLY",182,52,
        Set.of("x","y","width","height","scale","rotationZ","opacity","startFrame","endFrame","label","activity"));
    static List<Profile> approvedProfiles(){return List.of(SEMANTIC_PILL);}
    static boolean approved(Asset a){return a!=null&&SEMANTIC_PILL.id().equals(a.id())&&SEMANTIC_PILL.blobSha().equals(a.blobSha());}
}
