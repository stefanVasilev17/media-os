import {controlCenterApi,type ControlTask,type ControlView,type PaidPreview} from '../api/controlCenterApi';

export type SpecialistDetail = {task:ControlTask; view:ControlView};
export type DirectorSession={root:ControlTask;view:ControlView;children:SpecialistDetail[]};

export async function readDirectorSession(episodeId:string,rootId:string):Promise<DirectorSession>{
  const view=await controlCenterApi.view(episodeId,'director',rootId);
  const root=view.tasks.find(t=>t.id===rootId);
  if(!root || root.agent!=='director' || root.parentTaskId)throw new Error('Select a top-level Director task.');
  const members=view.delegatedTasks;
  if(!members)throw new Error('Director plan membership is unavailable. The matching backend release is required.');
  if(new Set(members.map(t=>t.id)).size!==members.length || members.length>6)throw new Error('Invalid delegation membership.');
  const children=await Promise.all(members.map(async member=>{
    const child=await controlCenterApi.view(episodeId,'director',member.id);
    const task=child.tasks.find(t=>t.id===member.id);
    if(!task || task.parentTaskId!==rootId || task.agent!==member.agent)throw new Error('Director delegation changed. Refresh before continuing.');
    return {task,view:child};
  }));
  return {root,view,children};
}

export function nextSpecialist(details:SpecialistDetail[]):SpecialistDetail|undefined {
  // Respect persisted delegation order. Never bypass an uncertain/in-flight child.
  const next=details.find(({task})=>task.state!=='COMPLETE');
  if(!next || !['QUEUED','WAITING_TOOLS'].includes(next.task.state)) return undefined;
  if((next.view.prerequisites||[]).some(task=>task.state!=='COMPLETE')) return undefined;
  return next;
}

export function validPaidPreview(preview:PaidPreview,now=Date.now()):boolean {
  return Boolean(preview.token && preview.model && Number.isSafeInteger(preview.maxChargeMicros)
    && preview.maxChargeMicros>0 && Number.isSafeInteger(preview.maxOutputTokens)
    && preview.maxOutputTokens>0 && Date.parse(preview.expiresAt)>now);
}

export function directorWorkspaceRoute(episodeId:string,taskId?:string):string {
  return '#/episodes/'+encodeURIComponent(episodeId)+'/control?'+new URLSearchParams({workspace:'director',...(taskId?{task:taskId}:{})});
}
