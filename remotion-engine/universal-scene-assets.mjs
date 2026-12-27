// Exact Director-approved graph reuse profiles. Approval scoped to these source pins and properties.
export const SEMANTIC_PILL=Object.freeze({
 id:'ATSemanticPill@legacy-v1',blobSha:'f815c849d1b77c7cbe609f74a15b8104e88a2ffe',component:'ATSemanticPill',status:'DIRECTOR_LOCKED_REUSE_ONLY',
 width:182,height:52,labelLimit:8,properties:Object.freeze(['x','y','width','height','scale','rotationZ','opacity','startFrame','endFrame','label','activity'])
});
export const PRIMARY_NODE=Object.freeze({
 id:'ATPrimaryNode@legacy-v1',blobSha:'54203dca0680da3f80ccb10e9cf3868378192778',component:'ATPrimaryNode',status:'DIRECTOR_LOCKED_REUSE_ONLY',
 width:828,height:688,labelLimit:18,properties:SEMANTIC_PILL.properties
});
export const approvedFlatProfiles=Object.freeze({[SEMANTIC_PILL.id]:SEMANTIC_PILL,[PRIMARY_NODE.id]:PRIMARY_NODE});
export const EP003_DATABASE=Object.freeze({id:'ep003-user-database@source-v1',blobSha:'a599dccc2a46a155db2bd839d86b1dac9444fdb4'});
const nativeSha='9ecc88a98954d9442e7cba3fcac25bb71624ec92';
export const approvedNativeProfiles=Object.freeze(Object.fromEntries([
 ['enterprise-server@4',[[-0.84,0,0],[0.84,0,0]]],
 ['network-gateway@4',[[0,-0.15,1.5],[0,-0.15,-1.4]]],
 ['database@1',[[-0.94,0,0],[0.94,0,0]]],
 ['payment-card@1',[]],
 ['payment-terminal@1',[[-0.71,0,0],[0.71,0,0]]],
 ['credential-vault@1',[[-0.95,0,0],[0.95,0,0]]]
].map(([id,ports])=>[id,Object.freeze({blobSha:nativeSha,ports:Object.freeze(ports.map(p=>Object.freeze(p)))})])));
export const approvedAsset=a=>!!a&&(
 (a.id===EP003_DATABASE.id&&a.blobSha===EP003_DATABASE.blobSha)
 || (Object.hasOwn(approvedFlatProfiles,a.id)&&approvedFlatProfiles[a.id].blobSha===a.blobSha)
 || (Object.hasOwn(approvedNativeProfiles,a.id)&&approvedNativeProfiles[a.id].blobSha===a.blobSha));
