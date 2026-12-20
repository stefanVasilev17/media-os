export type ControlTask = {id:string; agent:string; instruction:string; state:string; workflowId:string|null; createdAt:string; parentTaskId?:string|null};
export type ControlView = {
  domain:'PRODUCTION'|'ENGINEERING'; agents:string[]; providerConfigured:boolean;
  tasks:ControlTask[]; delegatedTasks?:ControlTask[]; renderEvidence?:{id:string;compositionId:string;status:string;progress:number;sizeBytes?:number|null;errorPresent:boolean;previewAvailable:boolean}[]; prerequisites?:ControlTask[]; reviewedKnowledge?:string[]; messages:{id:string;taskId:string;role:string;content:string;createdAt:string}[];
  artifacts:{call_id:string;title:string;content:string}[]; pendingTools:{id:string;name:string;arguments:string}[];
};
export type PaidPreview = {token:string;expiresAt:string;model:string;maxChargeMicros:number;maxOutputTokens:number};
export type ToolPreview = {token:string;callId:string;tool:string;arguments:string;writesDraft:boolean};
export type DelegationPlan={token:string;expiresAt:string;mode:string;assignments:{agent:string;instruction:string;dependsOn?:string[]}[]};
export type CodePreview={token:string;expiresAt:string;baseSha:string;source:string;testSource:string};
export type CodeStatus={enabled:boolean;job:Partial<{id:string;state:string;source:string;sourceSha:string;testOutput:string;compileExit:number;testExit:number}>};
export type EngineeringDraft={callId:string;baseCommit:string;resultJson:string;resultSha:string;state:string};
export type KnowledgePreview={token:string;expiresAt:string;note:string;sha:string};
export type GitHubPreview={token:string;expiresAt:string;repository:string;baseRef:string;baseCommit:string;proposalSha:string;branch:string;paths:string[];recovery:boolean};
export type GitHubPublication={state:string;branch:string;baseCommit:string;proposalSha:string;commitSha?:string;prNumber?:number};
export type GitHubFeedback={commitSha:string;checks:{name:string;status:string;conclusion:string}[];complete:boolean;releaseCommit?:string|null;deploymentCommit?:string|null;railway?:{service:string;state:string;description:string;detailsUrl:string}[]};
export type GitHubStatus={enabled:boolean;publication:Partial<GitHubPublication>};
export type ReviewPreview={token:string;expiresAt:string;digest:string;decision:string};
export type ProviderStatus={provider:string;model:string;secretPresent:boolean;gatewayEnabled:boolean;toolWorkflowEnabled:boolean;engineeringEnabled?:boolean;engineeringOngoing?:boolean;selectedEpisodePin?:string;maxChargeMicros:number;inputRate:number;outputRate:number};
const base=(episode:string|null)=>episode?'/api/v1/episodes/'+encodeURIComponent(episode)+'/control':'/api/v1/control/development';
async function req<T>(path:string,method='GET',body?:object,cap?:number):Promise<T>{
  const r=await fetch(path,{method,cache:'no-store',headers:{...(body?{'Content-Type':'application/json'}:{}),...(cap===undefined?{}:{'X-MediaOS-AI-Max-Charge-Micros':String(cap)})},...(body?{body:JSON.stringify(body)}:{})});
  if(!r.ok){
    if(r.status===409){
      const error=await r.json().catch(()=>null);
      if(error?.status==='UNCERTAIN')throw new Error('AI result not confirmed. Refresh to inspect the saved task. Do not retry the same operation.');
    }
    throw new Error('Request not confirmed (HTTP '+r.status+'). Refresh before taking another action.');
  }
  const raw=await r.text();
  try{return JSON.parse(raw) as T;}catch{return raw as T;}
}
export const controlCenterApi={
  view:(episode:string|null,agent:string,task?:string)=>req<ControlView>(base(episode)+'?'+new URLSearchParams({agent,...(task?{task}:{})})),
  enqueue:(episode:string|null,agent:string,instruction:string,requestId:string,parentTaskId?:string)=>req<ControlTask>(base(episode)+'/tasks','POST',{agent,instruction,requestId,...(parentTaskId?{parentTaskId}:{})}),
  provider:()=>req<ProviderStatus>('/api/v1/control/provider'),
  delegation:(episode:string|null,task:string,mode:string,token?:string)=>req<DelegationPlan|ControlTask[]>(base(episode)+'/tasks/'+encodeURIComponent(task)+'/delegation/'+(token?'apply':'preview'),'POST',{mode,...(token?{token}:{})}),
  codeStatus:(task:string)=>req<CodeStatus>(base(null)+'/tasks/'+encodeURIComponent(task)+'/code'),
  code:(task:string,lower:number,upper:number,token?:string)=>req<CodePreview|CodeStatus['job']>(base(null)+'/tasks/'+encodeURIComponent(task)+'/code/'+(token?'queue':'preview'),'POST',{lower,upper,...(token?{token}:{})}),
  knowledge:(episode:string|null,task:string,note:string,token?:string)=>req<KnowledgePreview>(base(episode)+"/tasks/"+encodeURIComponent(task)+"/knowledge/"+(token?"promote":"preview"),"POST",{note,...(token?{token}:{})}),
  engineeringDraft:(task:string)=>req<{draft:Partial<EngineeringDraft>}>(base(null)+'/tasks/'+encodeURIComponent(task)+'/model'),
  engineeringModel:(task:string,token?:string,cap?:number)=>req<PaidPreview|EngineeringDraft>(base(null)+'/tasks/'+encodeURIComponent(task)+'/model/'+(token?'start':'preview'),'POST',token?{token}:{},cap),
  githubFeedback:(task:string)=>req<GitHubFeedback>(base(null)+"/tasks/"+encodeURIComponent(task)+"/github/feedback","POST",{}),
  githubStatus:(task:string)=>req<GitHubStatus>(base(null)+"/tasks/"+encodeURIComponent(task)+"/github"),
  githubPublish:(task:string,token?:string)=>req<GitHubPreview|GitHubPublication>(base(null)+"/tasks/"+encodeURIComponent(task)+"/github/"+(token?"publish":"preview"),"POST",token?{token}:{}),
  engineeringReview:(task:string,decision:string,token?:string)=>req<ReviewPreview|EngineeringDraft>(base(null)+'/tasks/'+encodeURIComponent(task)+'/review/'+(token?'apply':'preview'),'POST',{decision,...(token?{token}:{})}),
  action:<T>(episode:string,task:string,action:string,tool?:string,token?:string,cap?:number)=>
    req<T>(base(episode)+'/tasks/'+encodeURIComponent(task)+'/actions/'+encodeURIComponent(action),'POST',{tool,token},cap)
};
export function controlRoute(episode:string|null,agent:string,task?:string){
  return (episode?'#/episodes/'+encodeURIComponent(episode)+'/control':'#/control/development')+'?'+new URLSearchParams({agent,...(task?{task}:{})});
}
