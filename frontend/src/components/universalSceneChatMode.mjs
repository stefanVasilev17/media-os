// UI binding only. The Backend independently verifies ownership, exact head and consent.
// Request the server's model-derived generation + independent review quote.
export const GRAPH_BUDGET=Object.freeze({maxCalls:3,maxMicros:0});
const uuid=v=>typeof v==='string'&&/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(v);
const sha=(v,n)=>typeof v==='string'&&v.length===n&&/^[a-f0-9]+$/.test(v);
export function checkedGraphHead(value){
 if(value==null)return null;
 if(!uuid(value.versionId)||!uuid(value.sourceRevisionId)||!sha(value.rootCommit,40)||!sha(value.graphSha256,64)||
    (value.parentVersionId!=null&&!uuid(value.parentVersionId))||(value.reviewRunId!=null&&!uuid(value.reviewRunId))||
    typeof value.editable!=='boolean')throw Error('Invalid universal scene identity');
 return value;
}
export function graphModeCanEdit(scene,locked){
 const head=checkedGraphHead(scene?.universal);
 return !!head?.editable&&!!scene?.enabled&&!locked;
}
export function graphSelectionMatches(head,task){
 return !!head?.editable&&head.versionId===task.sceneVersionId;
}
export function previewMatches(preview,task,baseCommit){
 return Number.isSafeInteger(preview.maxMicros)&&preview.maxMicros>0&&
     preview.baseCommit===baseCommit&&preview.maxCalls===task.maxCalls&&preview.maxMicros===task.maxMicros&&
     (preview.sceneVersionId??null)===(task.sceneVersionId??null);
}
export function resolvePreviewTask(preview,task,baseCommit){
 const resolved=task.sceneVersionId!=null&&task.maxMicros===0?{...task,maxMicros:preview.maxMicros}:task;
 return previewMatches(preview,resolved,baseCommit)?resolved:null;
}

// An eligible history message only enables preview; the server must independently revalidate the saved patch.
export function savedGraphRecoveryAvailable(head,attempt){
 return !!head?.editable&&uuid(attempt?.runId)&&attempt.status==='BLOCKED'&&attempt.phase==='UNIVERSAL_SCENE_EDIT'&&
     attempt.baseCommit===head.rootCommit&&typeof attempt.summary==='string'&&
     attempt.summary.endsWith('Saved patch replay: CORE_SCHEMA_VALID_NOW');
}
export function savedGraphReviewMatches(head,task,preview){
 return !!head?.editable&&uuid(task.id)&&task.sceneVersionId===head.versionId&&task.commitSha===head.rootCommit&&
     previewMatches(preview,{sceneVersionId:task.sceneVersionId,maxCalls:1,maxMicros:preview.maxMicros},head.rootCommit)&&
     uuid(preview.token)&&Number.isFinite(Date.parse(preview.expiresAt));
}

/** Never authorize a render on a history response that predates Director Chat's reviewed head. */
export function graphRenderBlocker(selection,history){
 if(selection?.busy)return 'A scene correction or its authorization is still active.';
 if(selection?.versionId!=null&&selection.versionId!==history?.universalVersionId)
  return 'Checking the latest reviewed scene version before rendering.';
 if(history?.universalVersionId&&history.universalRenderReady!==true)
  return 'Current graph must be independently reviewed and the matching renderer verified.';
 return '';
}

/** A Studio proposal is a display/preview hint, never a scene authorization. */
export function studioProposalMatches(head,proposal){
 return !!head?.editable&&!!proposal&&uuid(proposal.revision)&&uuid(proposal.version)&&
     head.sourceRevisionId===proposal.revision&&head.versionId===proposal.version&&
     typeof proposal.shot==='string'&&
     ((uuid(proposal.packageId)&&proposal.episodeId==null&&/^SHOT[0-9]{2,4}$/.test(proposal.shot))||
      (uuid(proposal.episodeId)&&proposal.packageId==null&&/^SHOT [0-9]{2,3}$/.test(proposal.shot)))&&
     typeof proposal.instruction==='string'&&!!proposal.instruction.trim()&&proposal.instruction.length<=1200;
}

// A graph-scoped request can answer or edit under one exact-version Flash grant.
// Keep the original explicit Pro path and the separately approved handoff unchanged.
export const STUDIO_PREFIX='[MEDIAOS_STUDIO_V1]\n';
export const STUDIO_SCENE_TOOLS_PREFIX=STUDIO_PREFIX+'[SCENE_TOOLS_V1]\n';
export function graphChatInstruction(message,graph,proposal){
 const text=message.trim();
 return graph&&!proposal&&!text.split(/\r?\n/).includes('MODEL: PRO')?STUDIO_SCENE_TOOLS_PREFIX+text:text;
}
export function directorMessageText(message){
 return typeof message==='string'&&message.startsWith(STUDIO_SCENE_TOOLS_PREFIX)?message.slice(STUDIO_SCENE_TOOLS_PREFIX.length):
  typeof message==='string'&&message.startsWith(STUDIO_PREFIX)?message.slice(STUDIO_PREFIX.length):message;
}
