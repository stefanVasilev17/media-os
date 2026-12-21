import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
const dir=await mkdtemp(path.join(tmpdir(),'ep007-shot03-frame-smoke-'));
const common={episodeKey:'EP007',durationInFrames:1133,sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104',expectedSourceCommit:'a'.repeat(40),voiceTakeId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previewOnly:false,directorCpuApproved:true};
const serveUrl=path.resolve('build'),browserExecutable='/app/chromium-software-webgl.sh';
const options={serveUrl,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'};
try{
 const priorProps={...common,shotKey:'SHOT01',cueFrames:{S01_B01:30,S01_B02:105,S01_B03:180,S01_B04:300,S01_B05:405,S01_B06:555,S01_B07:735,S01_B08:855,S01_B09:960}};
 const prior=await selectComposition({...options,id:'EP007-SHOT01-RSA-TRUST-V1-VISUAL',inputProps:priorProps});
 const priorPNG=path.join(dir,'synthetic-v5.png');
 await renderStill({...options,composition:prior,inputProps:priorProps,frame:1132,output:priorPNG,imageFormat:'png'});
 const inputProps={...common,shotKey:'SHOT02',durationInFrames:1200,cueFrames:{S02_B01:30,S02_B02:155,S02_B03:305,S02_B04:460,S02_B05:550,S02_B06:690,S02_B07:830,S02_B08:955,S02_B09:1100},previousRenderId:'5938d36f-14c2-4baa-af4b-9127a9ddab14',previousSourceCommit:'cb2585de3de7fe518d855da2477dfbd83c154e21',previousVideoSha256:'b'.repeat(64),previousFrameCount:1133,previousLastEncodedFrame:1132,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(priorPNG)).toString('base64')};
 const prior2=await selectComposition({...options,id:'EP007-SHOT02-ENCRYPTION-CORRIDOR-V1-VISUAL',inputProps});
 const prior2PNG=path.join(dir,'synthetic-shot02-v3.png');
 await renderStill({...options,composition:prior2,inputProps,frame:1199,output:prior2PNG,imageFormat:'png'});
 const props3={...common,shotKey:'SHOT03',durationInFrames:1350,cueFrames:{S03_B01:40,S03_B02:200,S03_B03:320,S03_B04:440,S03_B05:550,S03_B06:670,S03_B07:800,S03_B08:1010,S03_B09:1250},previousRenderId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previousSourceCommit:'c75e250899ecf8d6963bada1ea57a972d6b4ced5',previousVideoSha256:'c'.repeat(64),previousFrameCount:1200,previousLastEncodedFrame:1199,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(prior2PNG)).toString('base64')};
 const composition=await selectComposition({...options,id:'EP007-SHOT03-PUBLIC-KEY-V1-VISUAL',inputProps:props3});
 assert.equal(composition.durationInFrames,1350);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 for(const frame of [0,12,30,60,220,350,480,570,700,840,935,1035,1200,1349]){
  const output=path.join(dir,frame+'.png');
  await renderStill({...options,composition,inputProps:props3,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  console.log('EP007_SHOT03_FRAME_SMOKE_PASS frame='+frame+' 1920x1080');
 }
 console.log('EP007_SHOT03_NATIVE_FRAME_SMOKE_PASS 14/14 synthetic cue fixture; actual seam verified on production worker only');
 const lastProps3={...props3,durationInFrames:1539};
 const locked3=await selectComposition({...options,id:'EP007-SHOT03-PUBLIC-KEY-V1-VISUAL',inputProps:lastProps3});
 const locked3PNG=path.join(dir,'synthetic-shot03-v5.png');
 await renderStill({...options,composition:locked3,inputProps:lastProps3,frame:1538,output:locked3PNG,imageFormat:'png'});
 const props4={...common,shotKey:'SHOT04',durationInFrames:1350,cueFrames:{S04_B01:30,S04_B02:330,S04_B03:470,S04_B04:540,S04_B05:680,S04_B06:820,S04_B07:970,S04_B08:1100,S04_B09:1250},previousRenderId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previousSourceCommit:'fd23437de4d2c0acaf7823c0062ee03f1ceb0f22',previousVideoSha256:'d'.repeat(64),previousFrameCount:1539,previousLastEncodedFrame:1538,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(locked3PNG)).toString('base64')};
 const composition4=await selectComposition({...options,id:'EP007-SHOT04-RSA-MATH-V1-VISUAL',inputProps:props4});
 assert.equal(composition4.durationInFrames,1350);assert.equal(composition4.width,1920);assert.equal(composition4.height,1080);assert.equal(composition4.fps,30);
 for(const frame of [0,12,30,45,90,180,300,350,490,580,720,850,1000,1130,1349]){
  const output=path.join(dir,'shot04-'+frame+'.png');
  await renderStill({...options,composition:composition4,inputProps:props4,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  console.log('EP007_SHOT04_FRAME_SMOKE_PASS frame='+frame+' 1920x1080');
 }
 console.log('EP007_SHOT04_NATIVE_FRAME_SMOKE_PASS 15/15 synthetic delayed-example cue fixture; actual seam verified on production worker only');
 const last4PNG=path.join(dir,'synthetic-shot04-v4.png');
 await renderStill({...options,composition:composition4,inputProps:props4,frame:1349,output:last4PNG,imageFormat:'png'});
 const props5={...common,shotKey:'SHOT05',durationInFrames:1350,cueFrames:{S05_B01:120,S05_B02:250,S05_B03:380,S05_B04:510,S05_B05:680,S05_B06:820,S05_B07:970,S05_B08:1100,S05_B09:1250},previousRenderId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previousSourceCommit:'bfefc24ac2831558f87392a5fb5f33345ca7b1ea',previousVideoSha256:'e'.repeat(64),previousFrameCount:1350,previousLastEncodedFrame:1349,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(last4PNG)).toString('base64')};
 const composition5=await selectComposition({...options,id:'EP007-SHOT05-RSA-SCALE-V1-VISUAL',inputProps:props5});
 assert.equal(composition5.durationInFrames,1350);assert.equal(composition5.width,1920);assert.equal(composition5.height,1080);assert.equal(composition5.fps,30);
 for(const frame of [0,12,30,60,150,280,410,550,710,850,1000,1130,1349]){
  const output=path.join(dir,'shot05-'+frame+'.png');
  await renderStill({...options,composition:composition5,inputProps:props5,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  console.log('EP007_SHOT05_FRAME_SMOKE_PASS frame='+frame+' 1920x1080');
 }
 console.log('EP007_SHOT05_NATIVE_FRAME_SMOKE_PASS 13/13 synthetic fixture; actual seam verified on production worker only');
 const last5PNG=path.join(dir,'synthetic-shot05-v2.png');
 await renderStill({...options,composition:composition5,inputProps:props5,frame:1349,output:last5PNG,imageFormat:'png'});
 const props6={...common,shotKey:'SHOT06',durationInFrames:1500,cueFrames:{S06_B01:30,S06_B02:180,S06_B03:300,S06_B04:440,S06_B05:580,S06_B06:730,S06_B07:900,S06_B08:1080,S06_B09:1270,S06_B10:1400},previousRenderId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previousSourceCommit:'b20d9386b269049c673ac2051236d3ccc13f55f8',previousVideoSha256:'f'.repeat(64),previousFrameCount:1350,previousLastEncodedFrame:1349,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(last5PNG)).toString('base64')};
 const composition6=await selectComposition({...options,id:'EP007-SHOT06-AUTHENTICATION-V1-VISUAL',inputProps:props6});
 assert.equal(composition6.durationInFrames,1500);assert.equal(composition6.width,1920);assert.equal(composition6.height,1080);assert.equal(composition6.fps,30);
 for(const frame of [0,12,30,60,220,340,480,620,770,940,1120,1310,1440,1499]){
  const output=path.join(dir,'shot06-'+frame+'.png');
  await renderStill({...options,composition:composition6,inputProps:props6,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  console.log('EP007_SHOT06_FRAME_SMOKE_PASS frame='+frame+' 1920x1080');
 }
 console.log('EP007_SHOT06_NATIVE_FRAME_SMOKE_PASS 14/14 synthetic cue fixture; actual seam verified on production worker only');
}finally{await rm(dir,{recursive:true,force:true});}
