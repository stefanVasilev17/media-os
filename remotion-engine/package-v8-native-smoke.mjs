// Build-only candidate evidence. No production queue, media storage, AI or audio.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
import {v8BaseNodes,v8Cues} from './package-v8-graph.mjs';
import {syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
import {renderFixture} from './package-v8-render-fixture.mjs';
const dir=await mkdtemp(path.join(tmpdir(),'package-v8-parity-'));
const serveUrl=path.resolve('build-universal-scene-candidate');
const browserExecutable='/app/chromium-software-webgl.sh';
const id='Universal-Package-V8-Candidate-V1',width=1920,height=1080;
const plan={...syntheticSimpleProofPlan(),resultWidth:360};
const cueFrames=Object.fromEntries(Array.from({length:6},(_,i)=>['SHOT04-B0'+(i+1),90+i*30]));
const graph=()=>({version:'11111111-1111-4111-8111-111111111111',shot:'22222222-2222-4222-8222-222222222222',voiceSha256:'a'.repeat(64),frames:270,cueIds:v8Cues(cueFrames,270).map(c=>c.id),nodes:v8BaseNodes(plan)});
async function sample(frame,mode){
 const g=graph();
 if(mode==='edited'){const n=g.nodes.find(n=>n.id==='v8-verifier');n.properties.scale=1.2;n.properties.color='#FF00AA';}
 const inputProps={plan,graph:g,cueFrames,durationInFrames:270,reference:mode==='reference'};
 const actual=mode==='production'||mode==='production-edited';
 const bundle=actual?path.resolve('build'):serveUrl;
 const selectedId=actual?'EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL':mode==='reference'?'Universal-Package-V8-Historical-V1':id;
 const props=actual?{...renderFixture(mode==='production-edited'),previousLastFrameDataUri:'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jR1sAAAAASUVORK5CYII='}:inputProps;
 const composition=await selectComposition({serveUrl:bundle,id:selectedId,inputProps:props,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
 assert.equal(composition.width,width);assert.equal(composition.height,height);assert.equal(composition.fps,30);assert.equal(composition.durationInFrames,270);
 const output=path.join(dir,mode+'-'+frame+'.png');
 await renderStill({composition,serveUrl:bundle,inputProps:props,browserExecutable,frame,output,imageFormat:'png',timeoutInMilliseconds:120000,logLevel:'warn'});
 const data=execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin','-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1'],{timeout:30000,maxBuffer:8*1024*1024});
 assert.equal(data.length,width*height*3);return data;
}
function difference(a,b,x0=0,y0=0,x1=width,y1=height){
 let max=0,changed=0,total=0;
 for(let y=y0;y<y1;y++)for(let x=x0;x<x1;x++)for(let c=0;c<3;c++){
  const i=(y*width+x)*3+c,d=Math.abs(a[i]-b[i]);max=Math.max(max,d);changed+=d>2?1:0;total+=d;
 }
 return {max,changed,mean:total/((x1-x0)*(y1-y0)*3)};
}
try{
 let base;
 for(const frame of [65,155,225]){
  const reference=await sample(frame,'reference'),seed=await sample(frame,'seed');
  // Detect accidental blank output independently of equality.
  const pixel=(x,y)=>(y*width+x)*3;
  assert.notDeepEqual(reference.subarray(pixel(700,400),pixel(700,400)+3),reference.subarray(0,3));
  const d=difference(reference,seed);
  assert.ok(d.max<=8&&d.changed<=1000&&d.mean<=.005,'PACKAGE_V8_SEED_PARITY_FAILED '+JSON.stringify({frame,...d}));
  if(frame===155)base=seed;
  console.log('PACKAGE_V8_SEED_PARITY_PASS '+JSON.stringify({frame,...d}));
 }
 const edited=await sample(155,'edited');
 const target=difference(base,edited,450,330,1470,530);
 assert.ok(target.changed>1000,'PACKAGE_V8_SELECTIVE_EDIT_NOT_VISIBLE');
 // Upper process boxes, lower cards and captions remain outside edited verifier/rail area.
 for(const region of [[170,145,1820,255],[450,700,1460,825],[0,900,1920,1080]]){
  const d=difference(base,edited,...region);
  assert.ok(d.max<=8&&d.mean<=.005,'PACKAGE_V8_UNRELATED_PIXELS_CHANGED '+JSON.stringify({region,...d}));
 }
 const production=await sample(155,'production'),productionEdited=await sample(155,'production-edited');
 for(const [a,b] of [[base,production],[edited,productionEdited]]){const d=difference(a,b);assert.ok(d.max<=8&&d.changed<=1000&&d.mean<=.005,'PACKAGE_V8_PRODUCTION_PARITY_FAILED '+JSON.stringify(d));}
 console.log('PACKAGE_V8_NATIVE_PRODUCTION_PASS '+JSON.stringify({stills:9,target}));
}finally{await rm(dir,{recursive:true,force:true});}
