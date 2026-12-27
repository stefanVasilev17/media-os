// Exact existing locked reuse authority, not a promotion of candidate assets.
export const SEMANTIC_PILL=Object.freeze({
 id:'ATSemanticPill@legacy-v1',blobSha:'f815c849d1b77c7cbe609f74a15b8104e88a2ffe',component:'ATSemanticPill',status:'DIRECTOR_LOCKED_REUSE_ONLY',
 width:182,height:52,labelLimit:8,properties:Object.freeze(['x','y','width','height','scale','rotationZ','opacity','startFrame','endFrame','label','activity'])
});
export const PRIMARY_NODE=Object.freeze({
 id:'ATPrimaryNode@legacy-v1',blobSha:'54203dca0680da3f80ccb10e9cf3868378192778',component:'ATPrimaryNode',status:'DIRECTOR_LOCKED_REUSE_ONLY',
 width:828,height:688,labelLimit:18,properties:SEMANTIC_PILL.properties
});
export const approvedFlatProfiles=Object.freeze({[SEMANTIC_PILL.id]:SEMANTIC_PILL,[PRIMARY_NODE.id]:PRIMARY_NODE});
export const approvedAsset=a=>!!a&&Object.hasOwn(approvedFlatProfiles,a.id)&&approvedFlatProfiles[a.id].blobSha===a.blobSha;
