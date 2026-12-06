// Local component fixture, no real backend or external agent.
import {useCallback,useState} from 'react';
import {createRoot} from 'react-dom/client';
import {DirectorAcceptancePanel} from '../src/pages/DirectorAcceptancePanel';
const batch='11111111-1111-4111-8111-111111111111',hash='a'.repeat(64),context='b'.repeat(64);
const concepts=[{id:'22222222-2222-4222-8222-222222222222',conceptKey:'A',hash,payload:{title:'Synthetic concept A',hook:'Revised hook'}},{id:'33333333-3333-4333-8333-333333333333',conceptKey:'B',hash,payload:{title:'Synthetic concept B',hook:'Other hook'}}];
const finding={id:'feedback:synthetic',path:'payload.concepts[0].hook',severity:'MAJOR',status:'PARTIAL',evidenceSha256:'c'.repeat(64)};
let decision:Record<string,unknown>|null=null;
async function request<R>(_path:string,body?:unknown):Promise<R>{
  if(body!==undefined){
    const c=body as {conceptRevisionId:string;expectedContextHash:string;expectedConceptHash:string;confirmed:boolean;mandatoryReviewed:boolean;consequencesAcknowledged:boolean;decision:string;overrides:Record<string,unknown>[]};
    if(decision||c.expectedContextHash!==context||c.expectedConceptHash!==hash||!c.confirmed||!c.mandatoryReviewed||!c.consequencesAcknowledged||c.decision!=='ACCEPTED_WITH_OVERRIDE'||c.overrides.length!==1||c.overrides[0].category!=='EDITORIAL_DISCRETION'||c.overrides[0].majorConfirmed!==true||c.overrides[0].editorialOnlyConfirmed!==true)throw Error('Missing fixture gate');
    decision={id:batch,conceptRevisionId:c.conceptRevisionId,conceptHash:hash,contextHash:context,decision:c.decision,policyVersion:'mediaos.director-acceptance.v1.1',data:{qaRecommendation:'REVISION_REQUIRED'},actor:'director:fixture',auditId:batch,createdAt:'2026-12-06'};
    document.body.dataset.decisions='1';
    return decision as R;
  }
  return {draftBatchId:batch,sourceBatchId:batch,packetId:batch,sourceRevision:1,contextHash:context,revised:concepts.map(c=>({...c,key:c.conceptKey})),original:[{title:'Synthetic concept A',hook:'Original hook'},concepts[1].payload],feedback:[],revisionMetadata:{changedPaths:[finding.path]},qa:{recommendation:'REVISION_REQUIRED',reviews:[],regressions:[],learningReviews:[],unresolvedFeedbackIds:[finding.id],globalLearningStatus:'NOT_APPROVED'},outstanding:[{finding,evidence:{note:'Purely stylistic fixture'},editorialReviewPossible:true}],current:true,decision,provenance:'OFFLINE_UNATTESTED_V2'} as R;
}
function Fixture(){
  const [index,setIndex]=useState(0),[eligible,setEligible]=useState(false);
  const changed=useCallback((v:boolean)=>setEligible(v),[]);
  return <><button onClick={()=>{setEligible(false);setIndex(i=>1-i);}}>Change selected concept</button>
    <DirectorAcceptancePanel key={concepts[index].id} batchId={batch} concept={concepts[index]} request={request} disabled={false} approved={false} onEligibility={changed}/>
    <output aria-label="Separate approval eligibility">{eligible?'eligible':'blocked'}</output></>;
}
createRoot(document.getElementById('root')!).render(<Fixture/>);
