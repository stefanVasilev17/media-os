// UI binding only. The Backend independently verifies ownership, exact head and consent.
export const GRAPH_BUDGET=Object.freeze({maxCalls:3,maxMicros:3000000});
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
 return preview.baseCommit===baseCommit&&preview.maxCalls===task.maxCalls&&preview.maxMicros===task.maxMicros&&
     (preview.sceneVersionId??null)===(task.sceneVersionId??null);
}
