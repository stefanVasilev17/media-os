// JAVA-05B: read-only projection of the JAVA-05A Java response.
export type Finding = {id:string;fieldPath:string;severity:string;evidence:string;correction:string};
export type Entry = {finding:Finding;correction:{findingId:string;originalFieldPath:string;disposition:string;reason:string;changedPaths:string[];scope:string;proposedLearning:string|null};reevaluation:{findingId:string;fieldPath:string;status:string;evidence:string;nextAction:string};learningReview:{findingId:string;proposedLearning:string;recommendation:string;reason:string;regressionCheck:string}|null};
export type CorrectionHistory = {batchId:string;artifacts:{operation:string;requestId:string;sha256:string}[];entries:Entry[];regressions:Finding[];unresolvedClaims:string[];recommendation:string;advisoryOnly:true;globalLearningStatus:'NOT_APPROVED'};
const operations=['GENERATE_CONCEPTS','REVIEW_CONCEPTS','REVISE_CONCEPTS','REEVALUATE_CONCEPTS'];
const object=(v:unknown):v is Record<string,unknown>=>typeof v==='object'&&v!==null&&!Array.isArray(v);
const strings=(v:unknown):v is string[]=>Array.isArray(v)&&v.every(x=>typeof x==='string');
const fields=(v:unknown,keys:string[]):v is Record<string,unknown>=>object(v)&&keys.every(k=>typeof v[k]==='string');
const finding=(v:unknown)=>fields(v,['id','fieldPath','severity','evidence','correction'])&&['BLOCKER','MAJOR','MINOR'].includes(String(v.severity));
const uuid=(v:unknown)=>typeof v==='string'&&/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(v);
const entry=(v:unknown)=>{
  if(!object(v)||!finding(v.finding)||!object(v.finding))return false;
  const f=v.finding,j=v.correction,r=v.reevaluation,l=v.learningReview;
  if(!fields(j,['findingId','originalFieldPath','disposition','reason','scope'])||
     !strings(j.changedPaths)||!['CHANGED','RETAINED','DEFERRED'].includes(String(j.disposition))||
     (j.disposition==='CHANGED')!==(j.changedPaths.length>0)||!['CONCEPT','BATCH'].includes(String(j.scope))||
     !fields(r,['findingId','fieldPath','status','evidence','nextAction'])||
     !['RESOLVED','PARTIAL','UNRESOLVED','RETAINED','DEFERRED'].includes(String(r.status))||
     j.findingId!==f.id||r.findingId!==f.id||j.originalFieldPath!==f.fieldPath||r.fieldPath!==f.fieldPath)return false;
  if(j.proposedLearning===null)return l===null;
  return typeof j.proposedLearning==='string'&&fields(l,['findingId','proposedLearning','recommendation','reason','regressionCheck'])&&l.findingId===f.id&&l.proposedLearning===j.proposedLearning&&['ACCEPT_CANDIDATE','REFINE','REJECT'].includes(String(l.recommendation));
};
// Presentation guard only. The server remains the sole authority for artifact validity and access.
export function parseCorrectionHistory(value:unknown,batchId:string):CorrectionHistory {
  if(!object(value)||!uuid(batchId)||value.batchId!==batchId||value.advisoryOnly!==true||
     value.globalLearningStatus!=='NOT_APPROVED'||!['PASS_ADVISORY','REVISION_REQUIRED','BLOCKED'].includes(String(value.recommendation))||
     !Array.isArray(value.artifacts)||value.artifacts.length!==4||
     !value.artifacts.every((a,i)=>object(a)&&a.operation===operations[i]&&uuid(a.requestId)&&typeof a.sha256==='string'&&/^[a-f0-9]{64}$/.test(a.sha256))||
     new Set(value.artifacts.map(a=>a.requestId)).size!==4||
     !Array.isArray(value.entries)||!value.entries.length||!value.entries.every(entry)||
     new Set(value.entries.map(e=>e.finding.id)).size!==value.entries.length||
     !Array.isArray(value.regressions)||!value.regressions.every(finding)||!strings(value.unresolvedClaims))
    throw new Error('Correction history response did not match the advisory contract.');
  return value as unknown as CorrectionHistory;
}
export function correctionHistoryError(error:unknown):string {
  const match=error instanceof Error?/^HTTP (\d{3})\b/.exec(error.message):null;
  switch(match?.[1]){
    case '401':case '403':return 'Director access is required.';
    case '404':return 'Correction history is not enabled or is unavailable for this run.';
    case '409':return 'The current evidence chain is incomplete, conflicting or changed. Refresh task status before reviewing again.';
    case '503':return 'Verified evidence is temporarily unavailable. Review again when it is available.';
    default:return 'Correction history could not be loaded or validated. No history is displayed.';
  }
}
