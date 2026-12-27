// Exact existing locked reuse authority, not a promotion of candidate assets.
export const SEMANTIC_PILL=Object.freeze({
 id:'ATSemanticPill@legacy-v1',blobSha:'f815c849d1b77c7cbe609f74a15b8104e88a2ffe',component:'ATSemanticPill',status:'DIRECTOR_LOCKED_REUSE_ONLY',
 width:182,height:52,properties:Object.freeze(['x','y','width','height','scale','rotationZ','opacity','startFrame','endFrame','label','activity'])
});
export const approvedAsset=a=>a?.id===SEMANTIC_PILL.id&&a.blobSha===SEMANTIC_PILL.blobSha;
export const approvedFlatProfiles=Object.freeze({[SEMANTIC_PILL.id]:SEMANTIC_PILL});
