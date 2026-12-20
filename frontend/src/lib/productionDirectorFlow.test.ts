import {describe,it,expect,vi,afterEach} from 'vitest';
import {directorWorkspaceRoute,nextSpecialist,readDirectorSession,validPaidPreview,type SpecialistDetail} from './productionDirectorFlow';
import {controlCenterApi,type ControlTask,type ControlView} from '../api/controlCenterApi';
const ep='ep-009';
const root:ControlTask={id:'root',agent:'director',instruction:'Prepare a new video',state:'QUEUED',workflowId:null,createdAt:'now'};
const child=(id:string,state='QUEUED',parentTaskId='root'):ControlTask=>({id,agent:id,instruction:'Do '+id,state,workflowId:null,createdAt:'now',parentTaskId});
const view=(tasks:ControlTask[],prerequisites:ControlTask[]=[],delegatedTasks?:ControlTask[]):ControlView=>({domain:'PRODUCTION',agents:['director'],providerConfigured:true,tasks,prerequisites,delegatedTasks,messages:[],artifacts:[],pendingTools:[]});
const detail=(task:ControlTask,prerequisites:ControlTask[]=[]):SpecialistDetail=>({task,view:view([task],prerequisites)});
afterEach(()=>{vi.unstubAllGlobals();vi.restoreAllMocks();});
describe('one-chat production director',()=>{
  it('advances in persisted plan order and blocks uncertain or waiting prerequisites',()=>{
    const r=child('research','COMPLETE'),a=child('architect'),s=child('scriptwriter');
    expect(nextSpecialist([detail(r),detail(a,[r]),detail(s,[a])])?.task.id).toBe('architect');
    expect(nextSpecialist([detail(child('research','UNCERTAIN')),detail(a),detail(s)])).toBeUndefined();
    expect(nextSpecialist([detail(a,[child('research','STARTED')]),detail(s)])).toBeUndefined();
    expect(nextSpecialist([detail(child('research','WAITING_TOOLS')),detail(a)])?.task.id).toBe('research');
    expect(nextSpecialist([detail(r),detail(child('architect','COMPLETE'))])).toBeUndefined();
  });
  it('loads exact delegated memberships even when the child is absent from history',async()=>{
    const c=child('research');const f=vi.spyOn(controlCenterApi,'view').mockImplementation(async(_ep,_agent,id)=>id==='root'?view([root],[],[c]):view([c]));
    expect((await readDirectorSession(ep,'root')).children.map(t=>t.task.id)).toEqual(['research']);
    expect(f.mock.calls).toEqual([[ep,'director','root'],[ep,'director','research']]);
  });
  it('fails closed on absent, duplicate or wrong-parent membership',async()=>{
    const c=child('research');const f=vi.spyOn(controlCenterApi,'view');
    f.mockResolvedValueOnce(view([root]));await expect(readDirectorSession(ep,'root')).rejects.toThrow('membership');
    f.mockResolvedValueOnce(view([root],[],[c,c]));await expect(readDirectorSession(ep,'root')).rejects.toThrow('membership');
    f.mockResolvedValueOnce(view([root],[],[c])).mockResolvedValueOnce(view([child('research','QUEUED','other')]));await expect(readDirectorSession(ep,'root')).rejects.toThrow('changed');
  });
  it('requires an exact positive charge and unexpired preview',()=>{
    const p={token:'token',model:'deepseek-flash',maxChargeMicros:310000,maxOutputTokens:9000,expiresAt:'2030-01-01T00:00:00Z'};
    expect(validPaidPreview(p,0)).toBe(true);expect(validPaidPreview({...p,maxChargeMicros:0},0)).toBe(false);expect(validPaidPreview({...p,maxChargeMicros:1.5},0)).toBe(false);expect(validPaidPreview(p,Date.parse(p.expiresAt))).toBe(false);
  });
  it('keeps task identity in the single workspace URL',()=>{expect(directorWorkspaceRoute(ep,'root')).toBe('#/episodes/ep-009/control?workspace=director&task=root');});
  it('sends one scoped approval with the exact cost cap and never retries a failed dispatch',async()=>{
    const f=vi.fn().mockResolvedValue({ok:false,status:409,json:async()=>({status:'UNCERTAIN'})});vi.stubGlobal('fetch',f);
    await expect(controlCenterApi.action(ep,'research','start',undefined,'single-use',310000)).rejects.toThrow('Do not retry');
    expect(f).toHaveBeenCalledTimes(1);expect(f).toHaveBeenCalledWith('/api/v1/episodes/ep-009/control/tasks/research/actions/start',expect.objectContaining({headers:{'Content-Type':'application/json','X-MediaOS-AI-Max-Charge-Micros':'310000'},body:JSON.stringify({token:'single-use'})}));
  });
});
