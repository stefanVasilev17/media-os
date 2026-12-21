import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
const dir=await mkdtemp(path.join(tmpdir(),'ep007-shot02-frame-smoke-'));
const common={episodeKey:'EP007',durationInFrames:1133,sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104',expectedSourceCommit:'a'.repeat(40),voiceTakeId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previewOnly:false,directorCpuApproved:true};
const serveUrl=path.resolve('build'),browserExecutable='/app/chromium-software-webgl.sh';
const options={serveUrl,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'};
try{
 const priorProps={...common,shotKey:'SHOT01',cueFrames:{S01_B01:30,S01_B02:105,S01_B03:180,S01_B04:300,S01_B05:405,S01_B06:555,S01_B07:735,S01_B08:855,S01_B09:960}};
 const prior=await selectComposition({...options,id:'EP007-SHOT01-RSA-TRUST-V1-VISUAL',inputProps:priorProps});
 const priorPNG=path.join(dir,'synthetic-v5.png');
 await renderStill({...options,composition:prior,inputProps:priorProps,frame:1132,output:priorPNG,imageFormat:'png'});
 const inputProps={...common,shotKey:'SHOT02',durationInFrames:1200,cueFrames:{S02_B01:30,S02_B02:155,S02_B03:305,S02_B04:460,S02_B05:550,S02_B06:690,S02_B07:830,S02_B08:955,S02_B09:1100},previousRenderId:'5938d36f-14c2-4baa-af4b-9127a9ddab14',previousSourceCommit:'cb2585de3de7fe518d855da2477dfbd83c154e21',previousVideoSha256:'b'.repeat(64),previousFrameCount:1133,previousLastEncodedFrame:1132,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(priorPNG)).toString('base64')};
 const composition=await selectComposition({...options,id:'EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL',inputProps});
 assert.equal(composition.durationInFrames,1200);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 for(const frame of [0,12,30,190,355,490,580,740,875,1000,1199]){
  const output=path.join(dir,frame+'.png');
  await renderStill({...options,composition,inputProps,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  console.log('EP007_SHOT02_FRAME_SMOKE_PASS frame='+frame+' 1920x1080');
 }
 console.log('EP007_SHOT02_NATIVE_FRAME_SMOKE_PASS 11/11 synthetic cue fixture; actual seam verified on production worker only');
}finally{await rm(dir,{recursive:true,force:true});}
