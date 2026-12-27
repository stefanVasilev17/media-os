// Existing factory bundle, actual reviewed graph route. Build-only synthetic stills.
 // No production queue, media store, voice generation, model call or network source.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import {createHash} from 'node:crypto';
import assert from 'node:assert/strict';
import {SEMANTIC_PILL,PRIMARY_NODE,EP003_DATABASE} from './universal-scene-assets.mjs';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';

const uid=n=>String(n).padStart(8,'0')+'-1111-4111-8111-111111111111';
const sha='a'.repeat(40),voice='b'.repeat(64),digest=s=>createHash('sha256').update(s,'utf8').digest('hex');
const cues=[{beatId:'beat-1',anchor:'Request',startFrame:0,endFrame:90}];
const pin=p=>({id:p.id,blobSha:p.blobSha});
const graph=revision=>({version:uid(revision),parentVersion:uid(revision-1),shot:uid(4),voiceSha256:voice,frames:90,cueIds:['beat-1'],nodes:[
 {id:'card',kind:'container',properties:{x:400,y:400,width:revision===2?280:440,height:150,text:'Request',color:revision===2?'#123456':'#443377'}},
 {id:'service',kind:'asset',asset:pin(PRIMARY_NODE),properties:{x:1300,y:400,width:414,height:344,label:'Application server',activity:.5}},
 {id:'state',kind:'asset',asset:pin(SEMANTIC_PILL),properties:{x:1300,y:780,label:'Active',activity:.6}},
 {id:'ep003',kind:'asset',asset:pin(EP003_DATABASE),properties:{x:1700,y:790,width:252,height:280}},
 {id:'request',kind:'connector',properties:{from:'card',to:'service',packet:'request',speed:1,color:'#68E5FF'}}
]});
function input(revision){
 const g=graph(revision),universalGraphJson=JSON.stringify(g),universalTimingJson=JSON.stringify(cues);
 return {episodeKey:'EP009',shotKey:'SHOT01',workspaceShotKey:'SHOT 01',durationInFrames:90,
  voiceTakeId:uid(5),audioSha256:voice,expectedSourceCommit:sha,verifiedCues:cues,
  nativeBeats:[{anchor:'Request',objects:[{shape:'box',x:0,y:0,z:0,color:'#112233'}]}],
  universalVersionId:g.version,universalStreamId:g.shot,universalReviewRunId:uid(revision+10),
  universalGraphJson,universalGraphSha256:digest(universalGraphJson),universalTimingJson,
  universalTimingSha256:digest(universalTimingJson),universalCpuApproved:true};
}
const dir=await mkdtemp(path.join(tmpdir(),'universal-factory-smoke-'));
const serveUrl=path.resolve('build-factory'),browserExecutable='/app/chromium-software-webgl.sh';
const id='AT-FACTORY-REVISION-SHOT';
const rgb=file=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin','-i',file,
 '-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1'],{timeout:30000,maxBuffer:8*1024*1024});
async function sample(revision,frame){
 const inputProps=input(revision);
 assert.ok(validateRevisionRenderJob({compositionId:id,width:1920,height:1080,fps:30,durationInFrames:90,inputProps},sha));
 const composition=await selectComposition({serveUrl,id,inputProps,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
 assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);assert.equal(composition.durationInFrames,90);
 const output=path.join(dir,revision+'-'+frame+'.png');
 await renderStill({composition,serveUrl,inputProps,browserExecutable,frame,output,imageFormat:'png',timeoutInMilliseconds:120000,logLevel:'warn'});
 const pixels=rgb(output);assert.equal(pixels.length,1920*1080*3);return pixels;
}
const mean=(rgb,x,y,r=2)=>{
 let c=[0,0,0],n=0;
 for(let j=y-r;j<=y+r;j++)for(let i=x-r;i<=x+r;i++){
  const k=(j*1920+i)*3;for(let ch=0;ch<3;ch++)c[ch]+=rgb[k+ch];n++;
 }
 return c.map(v=>v/n);
};
const delta=(a,b)=>a.reduce((s,v,i)=>s+Math.abs(v-b[i]),0);
const regionDelta=(a,b,x,y,width,height)=>{
 let sum=0;
 for(let j=y;j<y+height;j++)for(let i=x;i<x+width;i++){
  const k=(j*1920+i)*3;for(let c=0;c<3;c++)sum+=Math.abs(a[k+c]-b[k+c]);
 }
 return sum/(width*height*3);
};
try{
 const before=await sample(2,15),after=await sample(3,15),later=await sample(3,45);
 // Independently calculated card edges: x=540 before, x=620 after. Interior
 // sample lies outside old card and inside new card; avoid label and connector.
 assert.ok(delta(mean(after,585,440),[68,51,119])<18,'resized card purple interior not present');
 assert.ok(delta(mean(before,585,440),mean(after,585,440))>35,'width correction not visible');
 assert.ok(delta(mean(before,400,445),[18,52,86])<18,'original blue card not present');
 assert.ok(regionDelta(before,after,1130,270,340,260)<=.2,'unrelated primary node changed');
 assert.ok(regionDelta(before,after,1215,755,170,50)<=.2,'unrelated semantic pill changed');
 assert.ok(regionDelta(before,after,1600,680,200,220)<=.2,'unrelated exact EP003 database changed');
 assert.ok(delta(mean(after,1300,280),mean(after,80,80))>12,'primary node not visibly rendered');
 // New connector x=620..1093, phase .25 at 15 and .75 at 45.
 // Sample 5px off the rail, inside the packet radius but outside rail stroke.
 const cyan=[104,229,255];
 assert.ok(delta(mean(after,738,405,1),cyan)<50,'Request packet missing at first phase');
 assert.ok(delta(mean(later,975,405,1),cyan)<50,'Request packet missing at later phase');
 assert.ok(delta(mean(after,975,405,1),mean(later,975,405,1))>65,'Request packet did not advance');
 console.log('UNIVERSAL_FACTORY_NATIVE_PASS '+JSON.stringify({stills:3,resize:true,recolor:true,unrelatedAssetsStable:true,ep003Preserved:true,requestMotion:true}));
}finally{await rm(dir,{recursive:true,force:true});}
