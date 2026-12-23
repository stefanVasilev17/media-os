import {createHash,randomUUID} from 'node:crypto';
import {constants,existsSync,lstatSync,readFileSync,readlinkSync,realpathSync} from 'node:fs';
import {chmod,copyFile,cp,mkdtemp,mkdir,readFile,rm,rmdir,stat,symlink,writeFile} from 'node:fs/promises';
import {networkInterfaces,tmpdir} from 'node:os';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {probeIsolation} from './candidate-isolation-probe.mjs';
import {requireReviewedScene,runBoundedChild} from './reviewed-scene-render.mjs';

// Pilot: the original EP0072/SHOT04 production envelope remains trusted.
// Only authenticated exact release jobs may reach the isolated candidate execution path.
const ENGINE=path.dirname(fileURLToPath(import.meta.url));
const SELF=fileURLToPath(import.meta.url);
const BASE='remotion-engine/src/episodes/ep0072/';
const WRAPPER=BASE+'Shot04GeneratedScene.tsx';
const VISUAL=BASE+'Shot04CreativeVisual.tsx';
const COMPOSITION='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL';
const SHA=/^[a-f0-9]{40}$/;
const DIGEST=/^[a-f0-9]{64}$/;
const UUID=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
const MAX_INPUT=24*1024*1024,MAX_OUTPUT=512*1024*1024;
const MAX_CANDIDATE=60000;
const TRUSTED_WRAPPER="import React from 'react';\nimport {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';\nimport {COMPOSITION,HOLD,requireProps,shot04State,type Props} from './shot04Timing';\nimport {Shot04CreativeVisual} from './Shot04CreativeVisual';\nexport {COMPOSITION as EP0072_SHOT04_COMPOSITION};\nexport function Shot04GeneratedScene(props:Props){\n const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot04State(frame,t);\n if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;\n return <AbsoluteFill>\n  <Shot04CreativeVisual frame={frame} s={s}/>\n  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}\n </AbsoluteFill>;\n}\n";
const sha256=s=>createHash('sha256').update(s).digest('hex');
const blob=b=>createHash('sha1').update('blob '+b.length+'\0').update(b).digest('hex');
const reject=code=>{throw Error(code);};

export function validateDynamicCandidate(candidateJson,digest,baseReader){
  if(typeof candidateJson!=='string'||Buffer.byteLength(candidateJson)>MAX_CANDIDATE||
    !DIGEST.test(digest??'')||sha256(candidateJson)!==digest)reject('DYNAMIC_CANDIDATE_DIGEST');
  const files=JSON.parse(candidateJson);
  if(!Array.isArray(files)||files.length<2||files.length>12)reject('DYNAMIC_CANDIDATE_SCOPE');
  const seen=new Set();
  for(const f of files){
    if(!f||Object.keys(f).sort().join(',')!=='content,originalBlob,path,role'||f.role!=='remotion-engineering'||
      typeof f.path!=='string'||seen.has(f.path)||
      !(f.path===WRAPPER||f.path===VISUAL||/^remotion-engine\/src\/episodes\/ep0072\/shot04-creative\/[A-Za-z0-9_-]+(?:\/[A-Za-z0-9_-]+)*\.(ts|tsx)$/.test(f.path))||
      typeof f.content!=='string'||!f.content.trim()||f.content.includes('\0')||Buffer.byteLength(f.content)>56000)
      reject('DYNAMIC_CANDIDATE_SCOPE');
    seen.add(f.path);
    const original=baseReader(f.path);
    if((original===null?null:blob(original))!==f.originalBlob)reject('DYNAMIC_BASE_BLOB');
    if(f.path===WRAPPER&&f.content!==TRUSTED_WRAPPER)reject('DYNAMIC_PRODUCTION_ENVELOPE');
  }
  if(!seen.has(WRAPPER)||!seen.has(VISUAL))reject('DYNAMIC_PRODUCTION_ENVELOPE');
  return files;
}
function baseReader(file){
  const absolute=path.join(ENGINE,file.slice('remotion-engine/'.length));
  if(!existsSync(absolute))return null;
  if(!lstatSync(absolute).isFile()||realpathSync(absolute)!==absolute)reject('DYNAMIC_BASE_PATH');
  return readFileSync(absolute);
}
export function validateDynamicJob(job,runtimeCommit,candidateJson){
  const p=job?.inputProps;
  if(job?.compositionId!==COMPOSITION||!p||!UUID.test(p.reviewedReleaseId??'')||
    !SHA.test(runtimeCommit??'')||p.dynamicRuntimeCommit!==runtimeCommit||
    p.expectedSourceCommit!==runtimeCommit||!SHA.test(p.dynamicSceneCommit??'')||!DIGEST.test(p.dynamicCandidateSha256??'')||
    typeof candidateJson!=='string'||sha256(candidateJson)!==p.dynamicCandidateSha256||
    !requireReviewedScene(job,runtimeCommit,runtimeCommit))
    reject('DYNAMIC_REVIEWED_JOB_REQUIRED');
  // The trusted parent prepares original predecessor/cues, and muxes approved PCM after render.
  // Do not pass audio buffers, storage URLs, tokens or arbitrary job properties into the child.
  const allowed=['episodeKey','shotKey','packageId','sourceSha256','narrationSha256','visualContract',
    'durationInFrames','audioOffsetFrames','cueFrames','voiceTakeId','audioSha256','expectedSourceCommit',
    'directorCpuApproved','previewOnly','renderPurpose','previousRenderId','previousSourceCommit',
    'previousVideoSha256','previousPngSha256','previousFrameCount','previousLastEncodedFrame','previousLastFrameDataUri'];
  return Object.fromEntries(allowed.map(k=>[k,p[k]]));
}
function namespaces(){return ['net','pid','mnt'].map(n=>readlinkSync('/proc/self/ns/'+n));}
export function isolationArgs(output,mode='--isolated-child'){
  if(!['--isolated-child','--probe-child'].includes(mode))reject('DYNAMIC_CHILD_MODE');
  const args=['--unshare-all','--disable-userns','--die-with-parent','--new-session','--clearenv',
    '--cap-drop','ALL','--proc','/proc','--dev','/dev','--size','1073741824','--tmpfs','/tmp'];
  for(const dir of ['/usr','/bin','/lib','/lib64','/etc/fonts'])if(existsSync(dir))args.push('--ro-bind',dir,dir);
  for(const name of ['src','node_modules','chromium-reviewed-webgl.sh','chromium-runtime',
    'dynamic-scene-runtime.mjs','candidate-isolation-probe.mjs','reviewed-scene-render.mjs']){
    args.push('--ro-bind',realpathSync(path.join(ENGINE,name)),'/engine/'+name);
  }
  // The only host write is one pre-created output file. No writable host directory.
  args.push('--bind',output,'/result.mp4','--remount-ro','/','--chdir','/tmp',
    '--setenv','PATH','/usr/local/bin:/usr/bin:/bin','--setenv','HOME','/tmp','--setenv','TMPDIR','/tmp',
    '--setenv','XDG_CACHE_HOME','/tmp','--setenv','XDG_RUNTIME_DIR','/tmp',
    '--setenv','NODE_ENV','production','--setenv','VK_ICD_FILENAMES','/engine/chromium-runtime/vk_swiftshader_icd.json',
    '--','/bin/sh','-ec','ulimit -f 524288; ulimit -n 1024; exec node /engine/dynamic-scene-runtime.mjs '+mode);
  return args;
}

// Require actual delegated cgroup-v2 limits for the whole compiler/browser process tree.
const LIMITS=Object.freeze({'memory.max':'2147483648','memory.swap.max':'0','pids.max':'128','cpu.max':'200000 100000'});
function cgroupParent(){
  const m=readFileSync('/proc/self/cgroup','utf8').trim().match(/^0::(\/[A-Za-z0-9_./-]*)$/);
  if(!m||m[1].split('/').includes('..'))reject('DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN');
  const root=realpathSync('/sys/fs/cgroup'),parent=realpathSync(path.join(root,m[1]));
  if(parent!==root&&!parent.startsWith(root+'/'))reject('DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN');
  const active=readFileSync(path.join(parent,'cgroup.subtree_control'),'utf8').trim().split(/\s+/);
  if(!['memory','pids','cpu'].every(c=>active.includes(c)))reject('DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN');
  return parent;
}
async function withCgroup(action){
  const group=path.join(cgroupParent(),'mediaos-dynamic-'+randomUUID());
  await mkdir(group);
  try{
    for(const [name,value] of Object.entries(LIMITS)){
      await writeFile(path.join(group,name),value);
      if((await readFile(path.join(group,name),'utf8')).trim()!==value)reject('DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN');
    }
    await writeFile(path.join(group,'memory.oom.group'),'1');
    // Verify availability of the kill switch before starting any child.
    await writeFile(path.join(group,'cgroup.kill'),'1');
    return await action(group);
  }finally{
    await writeFile(path.join(group,'cgroup.kill'),'1');
    for(let i=0;i<20;i++){
      try{await rmdir(group);break;}catch(e){if(i===19)throw e;await new Promise(r=>setTimeout(r,50));}
    }
  }
}
// The shell PID survives exec; a failed cgroup write must prevent any child execution.
export const CGROUP_ENTER_SCRIPT='printf "%s" "$$" > "$1/cgroup.procs"; shift; exec "$@"';
async function isolatedRun(group,args,options){
  // The trusted shell enters the resource group before exec. The child cannot see cgroupfs.
  await runBoundedChild('/bin/sh',['-ec',CGROUP_ENTER_SCRIPT,'mediaos-cgroup',group,'/usr/bin/bwrap',...args],options);
}

// Trusted synthetic probe uses the same mounts, namespaces and child entrypoint as execution.
function requireChildIsolation(p){
  const cap=readFileSync('/proc/self/status','utf8').match(/^CapEff:\s*([0-9a-f]+)$/m);
  const own=namespaces();
  if(!Array.isArray(p.hostNamespaces)||p.hostNamespaces.length!==own.length||
    p.hostNamespaces.some(n=>typeof n!=='string'||!n)||own.some((n,i)=>n===p.hostNamespaces[i])||
    !cap||BigInt('0x'+cap[1])!==0n||typeof p.sentinel!=='string'||existsSync(p.sentinel)||
    process.env.MEDIAOS_SYNTHETIC_PROBE_SECRET!==undefined||
    Object.values(networkInterfaces()).flat().some(n=>!n.internal))reject('DYNAMIC_CHILD_ISOLATION');
  const mounts=new Map(readFileSync('/proc/self/mountinfo','utf8').trim().split('\n').map(l=>{
    const f=l.split(' ');return [f[4],f[5].split(',')];
  }));
  for(const name of ['/','/engine/src','/engine/node_modules','/engine/dynamic-scene-runtime.mjs'])
    if(!mounts.get(name)?.includes('ro'))reject('DYNAMIC_CHILD_READ_ONLY_REQUIRED');
  for(const name of ['/tmp','/result.mp4'])
    if(!mounts.get(name)?.includes('rw'))reject('DYNAMIC_CHILD_OUTPUT_MOUNT_REQUIRED');
}
async function readInput(){
  let input='';for await(const chunk of process.stdin){input+=chunk;if(Buffer.byteLength(input)>MAX_INPUT)reject('DYNAMIC_INPUT_LIMIT');}
  return JSON.parse(input);
}
export async function verifyDynamicIsolation(){
  if(!probeIsolation().supported)return {supported:false,reason:'ISOLATION_PROBE_FAILED'};
  try{await withCgroup(async()=>{});}catch{return {supported:false,reason:'DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN'};}
  const dir=await mkdtemp(path.join(tmpdir(),'mediaos-dynamic-probe-'));
  try{
    await chmod(dir,0o700);
    const sentinel=path.join(dir,'host-only'),output=path.join(dir,'result.mp4'),nonce=randomUUID();
    await writeFile(sentinel,nonce,{mode:0o600,flag:'wx'});
    await writeFile(output,'',{mode:0o600,flag:'wx'});
    await withCgroup(group=>isolatedRun(group,isolationArgs(output,'--probe-child'),{cwd:dir,
      env:{PATH:'/usr/local/bin:/usr/bin:/bin',MEDIAOS_SYNTHETIC_PROBE_SECRET:nonce},
      input:JSON.stringify({hostNamespaces:namespaces(),sentinel,nonce}),timeout:180000}));
    if((await readFile(sentinel,'utf8'))!==nonce||(await readFile(output,'utf8'))!==nonce)
      return {supported:false,reason:'DYNAMIC_MOUNT_PROBE_FAILED'};
    return {supported:true,reason:'DYNAMIC_RUNTIME_PROVEN'};
  }catch{return {supported:false,reason:'DYNAMIC_MOUNT_PROBE_FAILED'};}
  finally{await rm(dir,{recursive:true,force:true});}
}
async function probeChild(){
  const p=await readInput();requireChildIsolation(p);
  if(!UUID.test(p.nonce??''))reject('DYNAMIC_PROBE_NONCE');
  await writeFile('/tmp/isolated-write',p.nonce,{flag:'wx'});
  // Trusted synthetic composition: compile and select, never render pixels or model source.
  const work='/tmp/probe';await mkdir(work);await symlink('/engine/node_modules',work+'/node_modules','dir');
  const entry=work+'/entry.tsx';
  await writeFile(entry,"import React from 'react';import {Composition,registerRoot} from 'remotion';import {ThreeCanvas} from '@remotion/three';const Scene=()=> <ThreeCanvas width={64} height={64}><mesh><boxGeometry/><meshBasicMaterial/></mesh></ThreeCanvas>;registerRoot(()=> <Composition id='Probe' component={Scene} durationInFrames={1} fps={30} width={64} height={64}/>);");
  const {bundle}=await import('@remotion/bundler');
  const {selectComposition}=await import('@remotion/renderer');
  const serveUrl=await bundle({entryPoint:entry,rootDir:work,publicDir:null,enableCaching:false,outDir:work+'/bundle'});
  const selected=await selectComposition({serveUrl,id:'Probe',inputProps:{},browserExecutable:'/engine/chromium-reviewed-webgl.sh',logLevel:'warn',timeoutInMilliseconds:60000});
  if(selected.durationInFrames!==1||selected.width!==64||selected.height!==64)reject('DYNAMIC_COMPILER_NOT_PROVEN');
  await writeFile('/result.mp4',await readFile('/tmp/isolated-write'));
}

// A fresh probe and an attestation inside the actual child are required for every execution.
// No fallback to the ordinary reviewed-source process, even on a compiler or sandbox failure.
export async function renderDynamicScene(job,runtimeCommit,candidateJson,outputPath){
  const props=validateDynamicJob(job,runtimeCommit,candidateJson);
  const files=validateDynamicCandidate(candidateJson,job.inputProps.dynamicCandidateSha256,baseReader);
  if(!(await verifyDynamicIsolation()).supported)reject('DYNAMIC_ISOLATION_NOT_PROVEN');
  const dir=await mkdtemp(path.join(tmpdir(),'mediaos-dynamic-'));
  try{
    await chmod(dir,0o700);
    const sentinel=path.join(dir,'host-only'),output=path.join(dir,'result.mp4');
    await writeFile(sentinel,'host-only',{mode:0o600,flag:'wx'});
    await writeFile(output,'',{mode:0o600,flag:'wx'});
    const payload=JSON.stringify({hostNamespaces:namespaces(),sentinel,files,props,frames:job.durationInFrames});
    if(Buffer.byteLength(payload)>MAX_INPUT)reject('DYNAMIC_INPUT_LIMIT');
    await withCgroup(group=>isolatedRun(group,isolationArgs(output),{cwd:dir,
      env:{PATH:'/usr/local/bin:/usr/bin:/bin',MEDIAOS_SYNTHETIC_PROBE_SECRET:'host-only'},input:payload,timeout:20*60*1000}));
    const result=await stat(output);
    if(!result.isFile()||result.size<100||result.size>MAX_OUTPUT)reject('DYNAMIC_OUTPUT_INVALID');
    await copyFile(output,outputPath,constants.COPYFILE_EXCL);
  }finally{await rm(dir,{recursive:true,force:true});}
}
async function isolatedChild(){
  const p=await readInput();requireChildIsolation(p);
  const work='/tmp/work';await mkdir(work);await cp('/engine/src',work+'/src',{recursive:true});
  await symlink('/engine/node_modules',work+'/node_modules','dir');
  for(const f of p.files){
    const target=path.join(work,f.path.slice('remotion-engine/'.length));
    await mkdir(path.dirname(target),{recursive:true});await writeFile(target,f.content);
  }
  // Only the chosen SHOT is registered. No generated root, config, dependencies or timing files.
  const entry=work+'/src/dynamic-entry.tsx';
  await writeFile(entry,"import React from 'react';import {Composition,registerRoot} from 'remotion';"+
    "import {Shot04GeneratedScene as Scene} from './episodes/ep0072/Shot04GeneratedScene';"+
    "registerRoot(()=> <Composition id='"+COMPOSITION+"' component={Scene} durationInFrames={"+p.frames+
    "} fps={30} width={1920} height={1080} defaultProps={{} as React.ComponentProps<typeof Scene>}/>);");
  const {bundle}=await import('@remotion/bundler');
  const {selectComposition,renderMedia}=await import('@remotion/renderer');
  const serveUrl=await bundle({entryPoint:entry,rootDir:work,publicDir:null,enableCaching:false,outDir:work+'/bundle'});
  const common={serveUrl,inputProps:p.props,browserExecutable:'/engine/chromium-reviewed-webgl.sh',logLevel:'warn',timeoutInMilliseconds:120000};
  const composition=await selectComposition({...common,id:COMPOSITION});
  if(composition.durationInFrames!==p.frames||composition.fps!==30||composition.width!==1920||composition.height!==1080)reject('DYNAMIC_COMPOSITION_MISMATCH');
  const output=work+'/visual.mp4';
  await renderMedia({...common,composition,codec:'h264',outputLocation:output,muted:true,imageFormat:'jpeg',jpegQuality:90,
    crf:18,x264Preset:'veryfast',hardwareAcceleration:'disable',overwrite:false,concurrency:1,disallowParallelEncoding:true,
    ffmpegOverride:({args})=>[...args.slice(0,-1),'-threads','2',args.at(-1)]});
  const result=await stat(output);
  if(!result.isFile()||result.size<100||result.size>MAX_OUTPUT)reject('DYNAMIC_OUTPUT_INVALID');
  await copyFile(output,'/result.mp4');
}
if(process.argv[1]===SELF){
  if(process.argv[2]==='--isolated-child')isolatedChild().catch(()=>{process.exitCode=1;});
  if(process.argv[2]==='--probe-child')probeChild().catch(()=>{process.exitCode=1;});
  if(process.argv[2]==='--probe')verifyDynamicIsolation().then(r=>{
    console.log(JSON.stringify(r));if(!r.supported)process.exitCode=1;
  }).catch(()=>{process.exitCode=1;});
}
