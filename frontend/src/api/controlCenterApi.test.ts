import {afterEach,describe,expect,it,vi} from 'vitest';
import {controlCenterApi,controlRoute} from './controlCenterApi';
const episode='11111111-2222-4333-8444-555555555555',task='aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee';
afterEach(()=>vi.unstubAllGlobals());
describe('MediaOS independent control center',()=>{
  it('keeps task links scoped to episode and agency',()=>{
    expect(controlRoute(episode,'object-engineer',task)).toBe('#/episodes/'+episode+'/control?agent=object-engineer&task='+task);
    expect(controlRoute(null,'java',task)).toBe('#/control/development?agent=java&task='+task);
  });
  it('keeps engineering intake separate and retains exact idempotency key',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify({id:task})});vi.stubGlobal('fetch',f);
    await controlCenterApi.enqueue(null,'java','Test change',task);
    expect(f).toHaveBeenCalledWith('/api/v1/control/development/tasks',expect.objectContaining({method:'POST',body:JSON.stringify({agent:'java',instruction:'Test change',requestId:task})}));
  });
  it('passes exact cost consent only on paid action and never retries failure',async()=>{
    const f=vi.fn().mockResolvedValue({ok:false,status:409,json:async()=>({})});vi.stubGlobal('fetch',f);
    await expect(controlCenterApi.action(episode,task,'continue',undefined,'token',123)).rejects.toThrow('HTTP 409');
    expect(f).toHaveBeenCalledTimes(1);
    expect(f).toHaveBeenCalledWith('/api/v1/episodes/'+episode+'/control/tasks/'+task+'/actions/continue',expect.objectContaining({headers:{'Content-Type':'application/json','X-MediaOS-AI-Max-Charge-Micros':'123'},body:'{"token":"token"}'}));
  });
  it('links follow-up only to the explicitly selected parent',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify({id:task})});vi.stubGlobal('fetch',f);
    await controlCenterApi.enqueue(episode,'object-engineer','Refine',task,'parent');
    expect(f).toHaveBeenCalledWith('/api/v1/episodes/'+episode+'/control/tasks',expect.objectContaining({body:JSON.stringify({agent:'object-engineer',instruction:'Refine',requestId:task,parentTaskId:'parent'})}));
  });
});
describe('Offline execution authorizations',()=>{
  it('uses the exact reviewed delegation mode and token with no paid header',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify([])});vi.stubGlobal('fetch',f);
    await controlCenterApi.delegation(episode,task,'MODEL_RESULT','reviewed');
    expect(f).toHaveBeenCalledWith('/api/v1/episodes/'+episode+'/control/tasks/'+task+'/delegation/apply',expect.objectContaining({method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({mode:'MODEL_RESULT',token:'reviewed'})}));
  });
  it('queues the approved bounded fixture only in development',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify({})});vi.stubGlobal('fetch',f);
    await controlCenterApi.code(task,-5,6,'fixture-review');
    expect(f).toHaveBeenCalledWith('/api/v1/control/development/tasks/'+task+'/code/queue',expect.objectContaining({body:JSON.stringify({lower:-5,upper:6,token:'fixture-review'})}));
  });
  it('reads provider state without submitting credentials',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify({secretPresent:false})});vi.stubGlobal('fetch',f);
    await controlCenterApi.provider();
    expect(f).toHaveBeenCalledWith('/api/v1/control/provider',expect.objectContaining({method:'GET',headers:{}}));
  });
});
describe('Engineering model and review',()=>{
  it('uses separate Engineering model scope and exact paid cap',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify({})});vi.stubGlobal('fetch',f);
    await controlCenterApi.engineeringModel(task,'reviewed',123);
    expect(f).toHaveBeenCalledWith('/api/v1/control/development/tasks/'+task+'/model/start',expect.objectContaining({headers:{'Content-Type':'application/json','X-MediaOS-AI-Max-Charge-Micros':'123'},body:JSON.stringify({token:'reviewed'})}));
  });
  it('reports an uncertain model result without repeating the request',async()=>{
    const f=vi.fn().mockResolvedValue({ok:false,status:409,json:async()=>({status:'UNCERTAIN'})});vi.stubGlobal('fetch',f);
    await expect(controlCenterApi.engineeringModel(task,'reviewed',123)).rejects.toThrow('Do not retry');
    expect(f).toHaveBeenCalledTimes(1);
  });
  it('review does not trigger a paid call or execute a patch',async()=>{
    const f=vi.fn().mockResolvedValue({ok:true,text:async()=>JSON.stringify({})});vi.stubGlobal('fetch',f);
    await controlCenterApi.engineeringReview(task,'REVIEWED','once');
    expect(f).toHaveBeenCalledWith('/api/v1/control/development/tasks/'+task+'/review/apply',expect.objectContaining({headers:{'Content-Type':'application/json'},body:JSON.stringify({decision:'REVIEWED',token:'once'})}));
  });
});
