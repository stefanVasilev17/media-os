import {createHash} from 'node:crypto';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';

export const SCENE_PLAN_COMPOSITION='AT-FACTORY-SCENE-PLAN';
export const SCENE_PLAN_CAPABILITY='AT-SCENE-PLAN-V1';
const CONTINUITY_SCOPE='ADMITTED_SCENE_PLAN_CONTINUITY_V2';
const REFERENCE='24f537d7eab6f819261edb649c41a93d2ce7c844';
const BLOB='54203dca0680da3f80ccb10e9cf3868378192778';
const MAX_AUDIO=24*1024*1024;
const MAX_FRAMES=9000;
const sha=/^[a-f0-9]{64}$/;
const commitPattern=/^[a-f0-9]{40}$/;
const uuid=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
const episode=/^EP(?:00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$/;
const require=(valid,message)=>{if(!valid)throw Error('SCENE_PLAN_'+message);};
const digest=bytes=>createHash('sha256').update(bytes).digest('hex');
const command=promisify(execFile);

/** No client-side approval: this checks an already authenticated, server-admitted row. */
export function validateScenePlanJob(job,commit,target){
  const p=job?.inputProps;
  require(job?.compositionId===SCENE_PLAN_COMPOSITION&&target===SCENE_PLAN_COMPOSITION&&commitPattern.test(commit??''),'WORKER_SCOPE');
  require(p&&['ADMITTED_SCENE_PLAN_V1',CONTINUITY_SCOPE].includes(p.scope)&&p.expectedSourceCommit===commit&&p.referenceCommit===REFERENCE,'SOURCE_IDENTITY');
  require(job.profile==='REVIEW'&&job.width===1920&&job.height===1080&&job.fps===30&&job.episodeId===null,'OUTPUT_PROFILE');
  require(uuid.test(job.renderId??'')&&uuid.test(p.packageId??'')&&uuid.test(p.renderRequestId??'')&&uuid.test(p.auditId??'')&&uuid.test(p.voiceTakeId??''),'IDENTITY');
  require(episode.test(p.episodeKey??'')&&p.episodeKey!=='EP900'&&(p.scope===CONTINUITY_SCOPE?/^SHOT(?:0[2-9]|[1-3][0-9]|40)$/.test(p.shotKey??''):p.shotKey==='SHOT01'),'PROTECTED_OR_SYNTHETIC');
  require(p.previewOnly===false&&p.directorCpuApproved===true&&p.prototypeBytesVerified===true,'APPROVAL');
  require(p.visualRevisionSha256===undefined||typeof p.visualRevisionSha256==='string'&&sha.test(p.visualRevisionSha256),'VISUAL_REVISION_IDENTITY');
  require(Number.isInteger(job.durationInFrames)&&job.durationInFrames>0&&job.durationInFrames<=MAX_FRAMES&&job.durationInFrames===p.durationInFrames&&Number.isInteger(p.maximumFrames)&&p.maximumFrames>=job.durationInFrames&&p.maximumFrames<=MAX_FRAMES,'FRAME_BUDGET');
  require(Number.isInteger(p.scriptRevision)&&p.scriptRevision>0&&Number.isInteger(p.audioBytes)&&p.audioBytes>=512&&p.audioBytes<=MAX_AUDIO,'VOICE_METADATA');
  require(typeof p.measuredSeconds==='string'&&/^\d{1,3}(?:\.\d{1,3})?$/.test(p.measuredSeconds),'VOICE_CLOCK');
  const [whole,fraction='']=p.measuredSeconds.split('.');const millis=Number(whole)*1000+Number(fraction.padEnd(3,'0'));
  require(millis>0&&Math.ceil(millis*30/1000)===job.durationInFrames,'VOICE_FRAME_CLOCK');
  for(const key of ['sourceSha256','previewSha256','scenePlanSha256','catalogSha256','referenceDependencySha256','narrationSha256','audioSha256','alignmentMetadataSha256','selectedPrototypeSha256'])require(typeof p[key]==='string'&&sha.test(p[key]),'DIGEST_'+key);
  require(Array.isArray(p.candidatePrototypeSha256s)&&p.candidatePrototypeSha256s.length===3&&p.candidatePrototypeSha256s.every(x=>typeof x==='string'&&sha.test(x))&&new Set(p.candidatePrototypeSha256s).size===3&&p.candidatePrototypeSha256s.includes(p.selectedPrototypeSha256),'PROTOTYPE_IDENTITY');
  require(typeof p.scenePlanJson==='string'&&Buffer.byteLength(p.scenePlanJson,'utf8')<=64000&&digest(p.scenePlanJson)===p.scenePlanSha256,'PLAN_BYTES');
  const wire=JSON.parse(p.scenePlanJson);
  const plan=p.scope===CONTINUITY_SCOPE?verifyContinuedWire(wire,p):wire;
  verifyScenePlanAdmissionPrefix(p,wire);
  require(plan&&plan.durationInFrames===job.durationInFrames&&sha.test(plan.fingerprint??'')&&Array.isArray(plan.nodes)&&plan.nodes.length>=1&&plan.nodes.length<=20&&Array.isArray(plan.flows)&&plan.flows.length<=40,'PLAN_SHAPE');
  require(plan.nodes.every(n=>n?.component==='ATPrimaryNode'&&n.blob===BLOB)&&plan.flows.every(f=>f?.component==='ATFlowArrow'&&f.blob===BLOB),'PLAN_COMPONENT_IDENTITY');
  // The actual Remotion composition also runs the shared strict parsePlan geometry/cue checks.
  return {props:p,seconds:millis/1000};
}

/** Check the compact immutable admission prefix as well as the separately hashed V2 wire.
 * SQL revalidates the live receipts; this cannot grant a worker lease or substitute for DB proof. */
function verifyScenePlanAdmissionPrefix(p,wire){
  if(p.scope!==CONTINUITY_SCOPE){require(p.predecessorLocks===undefined,'UNEXPECTED_V1_PREFIX');return;}
  const keys=['shotKey','renderId','videoSha256','reviewSha256','planWireSha256'];
  const prefix=p.predecessorLocks,ordinal=Number(p.shotKey.slice(4));
  require(Array.isArray(prefix)&&prefix.length===ordinal-1,'ADMISSION_PREFIX_COUNT');
  const ids=new Set();
  for(let i=0;i<prefix.length;i++){
    const item=prefix[i];
    require(item&&typeof item==='object'&&!Array.isArray(item)&&Object.keys(item).length===keys.length&&keys.every(k=>Object.hasOwn(item,k)),'ADMISSION_PREFIX_FIELDS');
    require(item.shotKey===`SHOT${String(i+1).padStart(2,'0')}`&&typeof item.renderId==='string'&&uuid.test(item.renderId)&&!ids.has(item.renderId),'ADMISSION_PREFIX_ORDER');
    require(keys.slice(2).every(k=>typeof item[k]==='string'&&sha.test(item[k])),'ADMISSION_PREFIX_HASH');
    ids.add(item.renderId);
  }
  require(keys.every(k=>prefix.at(-1)[k]===wire.predecessor[k]),'ADMISSION_PREDECESSOR_DRIFT');
}

/** Validate the V2 wire shape and deterministic predecessor digest. The backend
 * separately validates immutable DB admission and LOCKs. */
function verifyContinuedWire(w,p){
  const fields=(x,keys)=>x&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).length===keys.length&&keys.every(k=>Object.hasOwn(x,k));
  const exact=(x,keys)=>require(fields(x,keys),'CONTINUITY_FIELDS');
  exact(w,['scope','episodeKey','shotKey','plan','predecessor','predecessorStateSha256']);
  require(w.scope===CONTINUITY_SCOPE&&w.episodeKey===p.episodeKey&&w.shotKey===p.shotKey&&sha.test(w.predecessorStateSha256??''),'CONTINUITY_SCOPE');
  const prev=w.predecessor,plan=w.plan,ordinal=Number(p.shotKey.slice(4));
  exact(prev,['shotKey','renderId','videoSha256','reviewSha256','planWireSha256','phaseOffset','plan']);
  require(prev.shotKey===`SHOT${String(ordinal-1).padStart(2,'0')}`&&uuid.test(prev.renderId??'')&&['videoSha256','reviewSha256','planWireSha256'].every(k=>typeof prev[k]==='string'&&sha.test(prev[k])),'CONTINUITY_PREDECESSOR_IDENTITY');
  const prior=prev.plan;
  const nodeKeys=['id','component','blob','label','centerX','top','width','height','revealStart','revealEnd'];
  const flowKeys=['id','component','blob','startX','startY','endX','endY','startFrame','endFrame'];
  const integer=(n,min,max)=>Number.isInteger(n)&&n>=min&&n<=max;
  const id=/^[A-Za-z][A-Za-z0-9_-]{0,49}$/;
  function shape(x){
    exact(x,['durationInFrames','nodes','flows','fingerprint']);
    require(integer(x.durationInFrames,3,MAX_FRAMES)&&typeof x.fingerprint==='string'&&sha.test(x.fingerprint)&&Array.isArray(x.nodes)&&x.nodes.length>=1&&x.nodes.length<=20&&Array.isArray(x.flows)&&x.flows.length<=40,'CONTINUITY_PLAN_SHAPE');
    const ids=new Set();
    for(const n of x.nodes){exact(n,nodeKeys);require(typeof n.id==='string'&&id.test(n.id)&&!ids.has(n.id)&&n.component==='ATPrimaryNode'&&n.blob===BLOB&&typeof n.label==='string'&&n.label.trim()&&n.label.length<=40&&!/[\p{Cc}\p{Cf}]/u.test(n.label),'CONTINUITY_NODE');ids.add(n.id);
      require(integer(n.centerX,0,1920)&&integer(n.top,0,1080)&&integer(n.width,160,900)&&integer(n.height,120,800)&&n.centerX-n.width/2>=0&&n.centerX+n.width/2<=1920&&n.top+n.height<=1080&&integer(n.revealStart,0,x.durationInFrames-1)&&integer(n.revealEnd,n.revealStart+1,x.durationInFrames),'CONTINUITY_NODE_BOUNDS');}
    for(let i=0;i<x.nodes.length;i++)for(let j=i+1;j<x.nodes.length;j++){let a=x.nodes[i],b=x.nodes[j];require(!(Math.abs(a.centerX-b.centerX)<(a.width+b.width)/2&&a.top<b.top+b.height&&b.top<a.top+a.height),'CONTINUITY_NODE_OVERLAP');}
    for(const f of x.flows){exact(f,flowKeys);require(typeof f.id==='string'&&id.test(f.id)&&!ids.has(f.id)&&f.component==='ATFlowArrow'&&f.blob===BLOB&&integer(f.startX,0,1920)&&integer(f.endX,0,1920)&&integer(f.startY,0,1080)&&integer(f.endY,0,1080)&&f.startX<f.endX&&f.startY===f.endY&&integer(f.startFrame,0,x.durationInFrames-1)&&integer(f.endFrame,f.startFrame+1,x.durationInFrames),'CONTINUITY_FLOW');ids.add(f.id);
      const from=x.nodes.filter(n=>n.centerX+Math.ceil(n.width/2)===f.startX&&n.top+Math.floor(n.height/2)===f.startY),to=x.nodes.filter(n=>n.centerX-Math.ceil(n.width/2)===f.endX&&n.top+Math.floor(n.height/2)===f.endY);
      require(from.length===1&&to.length===1&&from[0]!==to[0]&&f.startFrame>=from[0].revealEnd&&f.startFrame>=to[0].revealEnd,'CONTINUITY_FLOW_PORT');
      require(!x.nodes.some(n=>n!==from[0]&&n!==to[0]&&f.startY>=n.top&&f.startY<=n.top+n.height&&f.startX<n.centerX+n.width/2&&f.endX>n.centerX-n.width/2),'CONTINUITY_ROUTE_CROSSES_NODE');}
  }
  shape(prior);shape(plan);
  require(integer(prev.phaseOffset,2*(ordinal-2),8999*(ordinal-2))&&prev.phaseOffset+prior.durationInFrames-1+plan.durationInFrames+ordinal-1<=180000,'CONTINUITY_FRAME_BUDGET');
  require(plan.nodes.length>=prior.nodes.length&&plan.flows.length>=prior.flows.length,'CONTINUITY_REMOVED_ELEMENT');
  const same=(a,b,keys)=>keys.every(k=>a[k]===b[k]);
  for(let i=0;i<prior.nodes.length;i++)require(same({...prior.nodes[i],revealStart:0,revealEnd:1},plan.nodes[i],nodeKeys),'CONTINUITY_NODE_CARRY');
  for(let i=0;i<prior.flows.length;i++)require(same({...prior.flows[i],startFrame:1,endFrame:2},plan.flows[i],flowKeys),'CONTINUITY_FLOW_CARRY');
  require(plan.nodes.slice(prior.nodes.length).every(n=>n.revealStart>0)&&plan.flows.slice(prior.flows.length).every(f=>f.startFrame>0),'CONTINUITY_NEW_ELEMENT_AT_SEAM');
  // Match Java's exact length-prefixed predecessor digest, not a JSON property order.
  const values=['mediaos.scene-plan.predecessor-state.v2',prev.shotKey,prev.renderId,prev.videoSha256,prev.reviewSha256,prev.planWireSha256,String(prev.phaseOffset),prior.fingerprint,String(prior.durationInFrames),'nodes',String(prior.nodes.length)];
  for(const n of prior.nodes)values.push(...nodeKeys.map(k=>String(n[k])));
  values.push('flows',String(prior.flows.length));for(const f of prior.flows)values.push(...flowKeys.map(k=>String(f[k])));
  const h=createHash('sha256');for(const v of values){const b=Buffer.from(v,'utf8'),len=Buffer.alloc(4);len.writeUInt32BE(b.length);h.update(len).update(b);}
  require(h.digest('hex')===w.predecessorStateSha256,'CONTINUITY_PREDECESSOR_DIGEST');
  return plan;
}

export async function readScenePlanVoice(response,p){
  require(response?.ok&&response.body&&typeof response.body.getReader==='function','APPROVED_AUDIO_UNAVAILABLE');
  const rawLength=response.headers.get('content-length');
  if(rawLength!==null)require(/^\d+$/.test(rawLength)&&Number(rawLength)===p.audioBytes,'AUDIO_CONTENT_LENGTH');
  const reader=response.body.getReader();const chunks=[];let total=0;
  try{while(true){const {value,done}=await reader.read();if(done)break;total+=value.byteLength;require(total<=MAX_AUDIO&&total<=p.audioBytes,'AUDIO_SIZE');chunks.push(Buffer.from(value));}}
  catch(error){await reader.cancel().catch(()=>undefined);throw error;}finally{reader.releaseLock();}
  const bytes=Buffer.concat(chunks,total);require(bytes.length===p.audioBytes&&digest(bytes)===p.audioSha256,'AUDIO_BYTES_OR_HASH');
  return bytes;
}

async function probe(file,countFrames=false){
  const args=['-v','error'];if(countFrames)args.push('-count_frames');
  args.push('-show_entries','format=duration:stream=codec_type,codec_name,width,height,r_frame_rate,nb_read_frames,start_time,duration,sample_rate,channels','-of','json',file);
  const result=await command('ffprobe',args,{timeout:120_000,maxBuffer:1024*1024});return JSON.parse(result.stdout);
}

export function verifyScenePlanAudioProbe(data,seconds){
  const streams=data?.streams??[];const a=streams.filter(s=>s.codec_type==='audio');
  require(a.length===1&&streams.length===1,'VOICE_TRACK_INVENTORY');
  const duration=Number(a[0].duration??data.format?.duration);
  require(Number.isFinite(duration)&&duration>0&&Math.abs(duration-seconds)<=0.08,'VOICE_DURATION_DRIFT');
}
export function verifyScenePlanOutputProbe(data,frames,seconds){
  const streams=data?.streams??[];const v=streams.filter(s=>s.codec_type==='video');const a=streams.filter(s=>s.codec_type==='audio');
  require(streams.length===2&&v.length===1&&a.length===1&&v[0].codec_name==='h264'&&a[0].codec_name==='aac'&&v[0].width===1920&&v[0].height===1080&&v[0].r_frame_rate==='30/1'&&Number(v[0].nb_read_frames)===frames&&a[0].sample_rate==='48000','OUTPUT_TRACKS_OR_FRAME_COUNT');
  const vd=Number(v[0].duration),ad=Number(a[0].duration),vs=Number(v[0].start_time),as=Number(a[0].start_time);
  require([vd,ad,vs,as].every(Number.isFinite)&&Math.abs(vs)<=0.002&&Math.abs(as)<=0.025&&Math.abs(vd-frames/30)<=0.002&&Math.abs(ad-seconds)<=0.08&&Math.abs(vd-ad)<=0.08,'OUTPUT_AV_CLOCK');
}

/** Only after claim. Fetch and verify the exact current Take before spending visual CPU. */
export async function prepareScenePlanVoice(job,commit,target,fetchVoice){
  const {props,seconds}=validateScenePlanJob(job,commit,target);
  const bytes=await readScenePlanVoice(await fetchVoice(job.renderId),props);
  const scratch=await fs.mkdtemp(path.join(os.tmpdir(),'mediaos-scene-plan-'));
  const audioPath=path.join(scratch,'approved-voice');
  try{
    await fs.writeFile(audioPath,bytes,{flag:'wx',mode:0o600});
    verifyScenePlanAudioProbe(await probe(audioPath),seconds);
    return {scratch,audioPath,seconds};
  }catch(error){await fs.rm(scratch,{recursive:true,force:true});throw error;}
}

/** Same original voice bytes, no TTS, no retiming or truncation. Retain the existing video frames. */
export async function muxScenePlanVoice(job,videoPath,prepared,fetchVoice){
  const p=job.inputProps;
  validateScenePlanJob(job,p.expectedSourceCommit,SCENE_PLAN_COMPOSITION);
  require(prepared&&digest(await fs.readFile(prepared.audioPath))===p.audioSha256,'SAVED_VOICE_BYTES');
  // Recheck the latest current selection immediately before mux. The backend checks it again on completion.
  await readScenePlanVoice(await fetchVoice(job.renderId),p);
  const output=path.join(prepared.scratch,'muxed.mp4');
  await command('ffmpeg',['-hide_banner','-v','error','-xerror','-nostdin','-i',videoPath,'-i',prepared.audioPath,
    '-map','0:v:0','-map','1:a:0','-c:v','copy','-c:a','aac','-b:a','160k','-ar','48000','-movflags','+faststart','-y',output],{timeout:120_000,maxBuffer:1024*1024});
  const probeResult=await probe(output,true);
  verifyScenePlanOutputProbe(probeResult,job.durationInFrames,prepared.seconds);
  const size=(await fs.stat(output)).size;require(size>=1024&&size<=256*1024*1024,'OUTPUT_SIZE');
  const bytes=await fs.readFile(output);
  require(bytes.length===size,'OUTPUT_SIZE_CHANGED');
  const evidence=scenePlanCompletionEvidence(job,probeResult,bytes,prepared.seconds);
  await fs.rename(output,videoPath);
  return evidence;
}

/** Native worker assertion, sent only with the exact bytes that passed the probe. */
export function scenePlanCompletionEvidence(job,probeResult,bytes,seconds){
  verifyScenePlanOutputProbe(probeResult,job.durationInFrames,seconds);
  const v=probeResult.streams.find(s=>s.codec_type==='video');
  const a=probeResult.streams.find(s=>s.codec_type==='audio');
  require(Buffer.isBuffer(bytes)&&bytes.length>=1024&&bytes.length<=256*1024*1024,'OUTPUT_SIZE');
  const p=job.inputProps;
  return {scope:'SCENE_PLAN_NATIVE_PROBE_V1',renderId:job.renderId,sourceCommit:p.expectedSourceCommit,
    planWireSha256:p.scenePlanSha256,audioSha256:p.audioSha256,videoSha256:digest(bytes),bytes:bytes.length,
    frames:Number(v.nb_read_frames),width:v.width,height:v.height,fps:v.r_frame_rate,
    videoCodec:v.codec_name,audioCodec:a.codec_name,audioSampleRate:Number(a.sample_rate),
    videoStart:Number(v.start_time),audioStart:Number(a.start_time),videoSeconds:Number(v.duration),audioSeconds:Number(a.duration)};
}

export function scenePlanCompletionHeader(evidence,bytes){
  require(evidence&&evidence.scope==='SCENE_PLAN_NATIVE_PROBE_V1'&&Buffer.isBuffer(bytes)
    &&evidence.bytes===bytes.length&&evidence.videoSha256===digest(bytes),'COMPLETION_BYTES_CHANGED');
  const value=Buffer.from(JSON.stringify(evidence),'utf8').toString('base64url');
  require(value.length<=4096,'COMPLETION_RECEIPT_SIZE');
  return value;
}
