// Vite development-only synthetic component fixture. Never calls MediaOS or a provider.
import {useState} from 'react';
import {createRoot} from 'react-dom/client';
import {FeedbackAwarePreview} from '../src/pages/FeedbackAwarePreview';

const id='11111111-1111-4111-8111-111111111111';
const sha='a'.repeat(64);
let requests=0;
let savedRequest:string|undefined;
async function request<R>(path:string,body?:unknown):Promise<R>{
  if(path.includes('?'))return {schemaVersion:'mediaos.feedback-aware-agent-input.v2',binding:{packetSha256:sha,inputSha256:sha},input:{packet:{concepts:[]}},directives:[{feedbackId:id,path:'payload.concepts[0].hook',editable:true}]} as R;
  const b=body as Record<string,unknown>;
  if(path.endsWith('/validate'))return {revisionSha256:sha,qaSha256:b.qaJson?sha:undefined,verdict:b.qaJson?{feedbackCount:1,changedFieldCount:1,unresolvedCount:1,regressionCount:0,recommendation:'REVISION_REQUIRED',advisoryOnly:true,deliveryVerified:false}:undefined} as R;
  if(path.endsWith('/import')){
    if(b.confirmImport!==true||b.expectedPacketSha256!==sha||b.expectedInputSha256!==sha||b.expectedRevisionSha256!==sha||b.expectedQaSha256!==sha)throw Error('Missing identity');
    if(savedRequest&&savedRequest!==b.requestId)throw Error('Duplicate request changed');
    savedRequest=String(b.requestId);requests++;
    document.body.dataset.importRequests=String(requests);
    if(requests===1)throw Error('Synthetic lost response');
    return {draftBatchId:id,provenance:'OFFLINE_UNATTESTED_V2',advisoryOnly:true,deliveryVerified:false,reviewerIdentityVerified:false,approvalAuthorized:false} as R;
  }
  throw Error('Unexpected fixture request');
}
function Fixture(){
  const [opened,setOpened]=useState('');
  return <><FeedbackAwarePreview path="/synthetic" request={request} disabled={false} onOpenDraft={setOpened}/><output aria-label="Opened draft">{opened}</output></>;
}
createRoot(document.getElementById('root')!).render(<Fixture/>);
