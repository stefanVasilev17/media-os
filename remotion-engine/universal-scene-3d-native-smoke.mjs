// Build-only verification of the approved Three.js route in the actual factory composition.
// A successful smoke is capability evidence, not a production render or real user acceptance.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
import {approvedAsset} from './universal-scene-assets.mjs';
import {createHash} from 'node:crypto';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';
const ids=["enterprise-server@4","network-gateway@4","database@1","payment-card@1","payment-terminal@1","credential-vault@1"],pin='9ecc88a98954d9442e7cba3fcac25bb71624ec92';
const positions=ids.map((_,i)=>({x:[320,960,1600][i%3],y:i<3?260:800}));
function input(mode){
 const nodes=mode==='blank'?[{id:'empty',kind:'container',properties:{opacity:0}}]:ids.map((assetId,i)=>({
  id:'model'+i,kind:'asset',asset:{id:assetId,blobSha:pin},
  properties:{...positions[i],z:0,scale:i===3&&mode==='enlarged'?1.02:.85,rotationX:.15,rotationY:-.25}
 }));
 if(mode==='orbit')nodes.push({id:'camera',kind:'camera',properties:{rotationX:.28,rotationY:.38,zoom:1}});
 const uid=n=>String(n).padStart(8,'0')+'-1111-4111-8111-111111111111';
 const voice='a'.repeat(64),sha='b'.repeat(40),digest=s=>createHash('sha256').update(s,'utf8').digest('hex');
 const verifiedCues=[{beatId:'beat-1',anchor:'Request',startFrame:0,endFrame:120}];
 const graph={version:uid(2),parentVersion:uid(1),shot:uid(3),voiceSha256:voice,frames:120,cueIds:['beat-1'],nodes};
 const universalGraphJson=JSON.stringify(graph),universalTimingJson=JSON.stringify(verifiedCues);
 return {episodeKey:'EP009',shotKey:'SHOT01',workspaceShotKey:'SHOT 01',durationInFrames:120,voiceTakeId:uid(4),
  audioSha256:voice,expectedSourceCommit:sha,verifiedCues,
  nativeBeats:[{anchor:'Request',objects:[{shape:'box',x:0,y:0,z:0,color:'#112233'}]}],
  universalVersionId:graph.version,universalStreamId:graph.shot,universalReviewRunId:uid(5),
  universalGraphJson,universalGraphSha256:digest(universalGraphJson),universalTimingJson,universalTimingSha256:digest(universalTimingJson),
  universalCpuApproved:true};
}

const id='AT-FACTORY-REVISION-SHOT';
const dir=await mkdtemp(path.join(tmpdir(),'universal-native-3d-'));
const serveUrl=path.resolve('build-factory');
const browserExecutable='/app/chromium-software-webgl.sh';
const rgb=file=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin','-i',file,
 '-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1'],{timeout:30000,maxBuffer:8*1024*1024});
async function sample(mode){
 const inputProps=input(mode);
 assert.ok(validateRevisionRenderJob({compositionId:id,width:1920,height:1080,fps:30,durationInFrames:120,inputProps},'b'.repeat(40)));
 const composition=await selectComposition({serveUrl,id,inputProps,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
 assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);assert.equal(composition.durationInFrames,120);
 const output=path.join(dir,mode+'.png');
 await renderStill({composition,serveUrl,inputProps,browserExecutable,frame:31,output,imageFormat:'png',timeoutInMilliseconds:120000,logLevel:'warn'});
 const data=rgb(output);assert.equal(data.length,1920*1080*3);return data;
}
function difference(a,b,region,threshold=36){
 let count=0,total=0;
 for(let y=region.y0;y<region.y1;y++)for(let x=region.x0;x<region.x1;x++){
  const i=(y*1920+x)*3;
  const delta=Math.abs(a[i]-b[i])+Math.abs(a[i+1]-b[i+1])+Math.abs(a[i+2]-b[i+2]);
  if(delta>threshold)count++;
  total+=delta;
 }
 return {count,mean:total/((region.x1-region.x0)*(region.y1-region.y0)*3)};
}
const regions=positions.map(({x,y})=>({x0:x-280,x1:x+280,y0:y-240,y1:y+240}));
try{
 for(const assetId of ids)assert.equal(approvedAsset({id:assetId,blobSha:pin}),true);
 const blank=await sample('blank'),base=await sample('base'),enlarged=await sample('enlarged'),orbit=await sample('orbit');
 const footprint=regions.map(region=>difference(base,blank,region).count);
 for(let i=0;i<ids.length;i++)assert.ok(footprint[i]>1000,'NATIVE_MODEL_NOT_VISIBLE '+ids[i]);
 const cardArea=difference(enlarged,blank,regions[3]).count;
 assert.ok(cardArea>footprint[3]*1.15,'PAYMENT_CARD_SCALE_NOT_VISIBLE '+JSON.stringify({before:footprint[3],after:cardArea}));
 for(let i=0;i<ids.length;i++)if(i!==3)
  assert.ok(difference(base,enlarged,regions[i]).mean<=.25,'UNRELATED_NATIVE_MODEL_CHANGED '+ids[i]);
 const cameraChange=difference(base,orbit,{x0:0,x1:1920,y0:0,y1:1080});
 assert.ok(cameraChange.count>5000,'NATIVE_CAMERA_ORBIT_NOT_VISIBLE');
 console.log('UNIVERSAL_3D_APPROVED_FACTORY_NATIVE_PASS '+JSON.stringify({stills:4,models:ids,footprint,cardArea,cameraChangedPixels:cameraChange.count}));
}finally{await rm(dir,{recursive:true,force:true});}
