import {validatePackageGraphJob} from './package-v8-render-contract.mjs';
import {spawn} from 'node:child_process';
import {constants,writeSync} from 'node:fs';
import {access,chmod,chown,copyFile,lstat,mkdtemp,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {fileURLToPath} from 'node:url';

// Release policy, not an arbitrary untrusted-code sandbox. The operator must
// review the exact complete tree before allowing a Worker build/deployment.
const SHA=/^[a-f0-9]{40}$/;
const UUID=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
const MAX_INPUT_BYTES=24*1024*1024;
const MAX_OUTPUT_BYTES=512*1024*1024;
const MAX_RUN_MS=20*60*1000;
const ENGINE=path.dirname(fileURLToPath(import.meta.url));
const BROWSER=path.join(ENGINE,'chromium-reviewed-webgl.sh');
const UID=65534,GID=65534;
const LEGACY_REVIEW_COMPOSITIONS=new Set(['EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL','AT-FACTORY-REVISION-SHOT']);
function reviewedComposition(job){
  if(!job.inputProps.reviewedReleaseId)return LEGACY_REVIEW_COMPOSITIONS.has(job.compositionId);
  return UUID.test(job.inputProps.reviewedReleaseId)&&
    (job.compositionId==='AT-FACTORY-REVISION-SHOT'||/^EP(?:004|005|006|007|0072)-SHOT[0-9]{2}-[A-Z0-9-]+-VISUAL$/.test(job.compositionId));
}

export function requireReviewedScene(job,source,ownerReviewedSource){
  const p=job?.inputProps;
  if(!p||!Object.hasOwn(p,'sourceRevisionId'))return false;
  if(!UUID.test(p.sourceRevisionId??'')||!SHA.test(source)||source!==ownerReviewedSource||p.expectedSourceCommit!==source||
    p.directorCpuApproved!==true||p.previewOnly!==false||job.profile!=='REVIEW'||
    !UUID.test(job.renderId??'')||!Number.isInteger(job.durationInFrames)||job.durationInFrames<1||job.durationInFrames>9054||
    job.fps!==30||job.width!==1920||job.height!==1080||!reviewedComposition(job))
    throw Error('REVIEWED_SCENE_EXACT_OWNER_SOURCE_AND_CPU_APPROVAL_REQUIRED');
  return true;
}

export function reviewedEnvironment(jobDir,display){
  if(!/^:\d{1,4}(?:\.\d+)?$/.test(display??''))throw Error('REVIEWED_SCENE_PRIVATE_DISPLAY_REQUIRED');
  return {PATH:'/usr/local/bin:/usr/bin:/bin',HOME:jobDir,TMPDIR:jobDir,XDG_CACHE_HOME:jobDir,XDG_RUNTIME_DIR:jobDir,DISPLAY:display,
    NODE_ENV:'production',VK_ICD_FILENAMES:path.join(ENGINE,'chromium-runtime','vk_swiftshader_icd.json')};
}

// Dedicated numeric-only progress channel. No child logs or credentials cross it.
function readProgress(stream,report){
  let line='',discard=false,last=5;
  stream.setEncoding('utf8');
  stream.on('data',chunk=>{
    for(const ch of chunk){
      if(ch==='\n'){
        if(!discard&&/^P:(?:[5-9]|[1-7][0-9]|8[0-9])$/.test(line)){
          const value=Number(line.slice(2));
          if(value>last){last=value;try{report(value);}catch{}}
        }
        line='';discard=false;
      }else if(!discard){
        if(line.length<8)line+=ch;else{line='';discard=true;}
      }
    }
  });
  stream.on('error',()=>{});
}
export function runBoundedChild(command,args,{cwd,env,input,timeout=MAX_RUN_MS,spawnProcess=spawn,onProgress}={}){
  return new Promise((resolve,reject)=>{
    const report=typeof onProgress==='function';
    const child=spawnProcess(command,args,{cwd,env,detached:true,stdio:report?['pipe','ignore','ignore','pipe']:['pipe','ignore','ignore']});
    if(report&&child.stdio[3])readProgress(child.stdio[3],onProgress);
    let timedOut=false,settled=false;
    const kill=()=>{try{process.kill(-child.pid,'SIGKILL');}catch{}};
    const done=err=>{if(settled)return;settled=true;clearTimeout(timer);kill();err?reject(err):resolve();};
    const timer=setTimeout(()=>{timedOut=true;kill();},timeout);
    child.once('error',()=>done(Error('REVIEWED_SCENE_CHILD_START_FAILED')));
    child.once('close',code=>done(timedOut?Error('REVIEWED_SCENE_TIMEOUT'):code===0?null:Error('REVIEWED_SCENE_CHILD_FAILED')));
    child.stdin.on('error',()=>{});
    child.stdin.end(input);
  });
}

export async function renderReviewedScene(job,source,ownerReviewedSource,outputPath,{display=process.env.DISPLAY,syntheticFrameRange,trustedPlanBundle=false,trustedPackageGraph=false,selectOnly=false,onProgress}={}){
  if(trustedPackageGraph){
    if(!trustedPlanBundle||selectOnly)throw Error('PACKAGE_V8_TRUSTED_BUNDLE_REQUIRED');
    const {plan,graph}=validatePackageGraphJob(job,source,ownerReviewedSource);
    const approvedKeys=['episodeKey','shotKey','packageId','sourceSha256','narrationSha256','visualContract','durationInFrames','audioOffsetFrames','cueFrames','voiceTakeId','audioSha256','expectedSourceCommit','directorCpuApproved','previewOnly','renderPurpose','previousRenderId','previousSourceCommit','previousVideoSha256','previousPngSha256','previousFrameCount','previousLastEncodedFrame','previousLastFrameDataUri'];
    const inputProps=Object.fromEntries(approvedKeys.map(k=>[k,job.inputProps[k]]));
    job={...job,inputProps:{...inputProps,scenePlan:plan,packageGraph:graph}};
  }else if(!requireReviewedScene(job,source,ownerReviewedSource))throw Error('REVIEWED_SCENE_REVISION_REQUIRED');
  if(process.getuid?.()!==0)throw Error('REVIEWED_SCENE_UID_DROP_UNAVAILABLE');
  if(trustedPlanBundle&&job.compositionId!=='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL')throw Error('SCENE_PLAN_COMPOSITION');
  if(selectOnly&&!trustedPlanBundle)throw Error('SCENE_PLAN_PROBE_ONLY');
  const bundle=path.join(ENGINE,trustedPlanBundle?'build-scene-plan':['AT-FACTORY-SHOT','AT-FACTORY-REVISION-SHOT'].includes(job.compositionId)?'build-factory':'build');
  await access(path.join(bundle,'index.html'),constants.R_OK);
  const dir=await mkdtemp(path.join(tmpdir(),'mediaos-reviewed-scene-'));
  try{
    await chmod(dir,0o700);await chown(dir,UID,GID);
    const output=path.join(dir,'render.mp4');
    // Only fixed render metadata and already prepared approved visual input cross this boundary.
    const payload=JSON.stringify({compositionId:job.compositionId,durationInFrames:job.durationInFrames,fps:job.fps,width:job.width,height:job.height,
      inputProps:job.inputProps,bundle,output,selectOnly,reportProgress:typeof onProgress==='function'&&!selectOnly,...(syntheticFrameRange?{frameRange:syntheticFrameRange}:{})});
    if(Buffer.byteLength(payload)>MAX_INPUT_BYTES)throw Error('REVIEWED_SCENE_INPUT_LIMIT');
    await runBoundedChild('/bin/setpriv',['--reuid='+UID,'--regid='+GID,'--clear-groups','--no-new-privs','--',process.execPath,fileURLToPath(import.meta.url),'--render-child'],
      {cwd:dir,env:reviewedEnvironment(dir,display),input:payload,timeout:selectOnly||syntheticFrameRange?180000:MAX_RUN_MS,onProgress:selectOnly?undefined:onProgress});
    if(selectOnly)return;
    const stat=await lstat(output);
    if(!stat.isFile()||stat.nlink!==1||stat.size<100||stat.size>MAX_OUTPUT_BYTES)throw Error('REVIEWED_SCENE_OUTPUT_INVALID');
    await copyFile(output,outputPath,constants.COPYFILE_EXCL);
  }finally{await rm(dir,{recursive:true,force:true});}
}

async function childMain(){
  if(process.getuid?.()!==UID||process.getgid?.()!==GID||process.getgroups?.().some(g=>g!==GID))throw Error('REVIEWED_SCENE_UID_REQUIRED');
  let input='';for await(const chunk of process.stdin){input+=chunk;if(Buffer.byteLength(input)>MAX_INPUT_BYTES)throw Error('REVIEWED_SCENE_INPUT_LIMIT');}
  const p=JSON.parse(input);
  const {selectComposition,renderMedia}=await import('@remotion/renderer');
  const common={serveUrl:p.bundle,inputProps:p.inputProps,browserExecutable:BROWSER,timeoutInMilliseconds:120_000,logLevel:'warn'};
  const composition=await selectComposition({...common,id:p.compositionId});
  if(composition.durationInFrames!==p.durationInFrames||composition.fps!==p.fps||composition.width!==p.width||composition.height!==p.height)
    throw Error('REVIEWED_SCENE_COMPOSITION_MISMATCH');
  if(p.selectOnly===true)return;
  let last=5;
  const onProgress=({progress})=>{
    if(p.reportProgress!==true||!Number.isFinite(progress))return;
    const value=5+Math.floor(Math.max(0,Math.min(1,progress))*84);
    if(value>last){last=value;try{writeSync(3,'P:'+value+'\n');}catch{}}
  };
  await renderMedia({...common,onProgress,composition,codec:'h264',outputLocation:p.output,imageFormat:'jpeg',jpegQuality:90,crf:18,x264Preset:'veryfast',hardwareAcceleration:'disable',overwrite:false,concurrency:1,disallowParallelEncoding:true,ffmpegOverride:({args})=>[...args.slice(0,-1),'-threads','2',args.at(-1)],...(p.frameRange?{frameRange:p.frameRange}:{})});
}
if(process.argv[1]===fileURLToPath(import.meta.url)&&process.argv[2]==='--render-child')childMain().catch(()=>{process.exitCode=1;});
