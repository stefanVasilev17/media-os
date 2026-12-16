// Isolated native pixels only: no production media, credentials, queue or paid calls.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {AT_PREMIUM_PALETTE} from './src/components/architectural-thinking/ATPremiumGlassV1.ts';
import {execFileSync} from 'node:child_process';
import {COMPOSITION,PACKAGE,SOURCE,NARRATION,PREVIOUS_RENDER,PREVIOUS_COMMIT,PREVIOUS_VIDEO_SHA,PREVIOUS_PNG_SHA,IDS,LEAD} from './src/episodes/ep0072/shot03Timing.ts';
const dir=await mkdtemp(path.join(tmpdir(),'shot03-native-pixels-'));
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:8*1024*1024});
const pixels=file=>ff(['-i',file,'-f','rawvideo','-pix_fmt','rgb24','-']);
const digest=bytes=>createHash('sha256').update(bytes).digest('hex');
const browser=process.env.CHROMIUM_PATH||'/app/chromium-software-webgl.sh';
const common={serveUrl:path.resolve('build'),browserExecutable:browser,timeoutInMilliseconds:120000,logLevel:'warn'};
try{
 const predecessor=path.join(dir,'synthetic-only.png');
 ff(['-f','lavfi','-i','color=c=0x203040:s=1920x1080','-frames:v','1','-c:v','png','-threads','1',predecessor]);
 const previous=await readFile(predecessor),priorPixels=digest(pixels(predecessor));
 const props={episodeKey:'EP0072',shotKey:'SHOT03',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:'LOCAL-TRUST-V1',renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:'00000000-0000-4000-8000-000000000001',expectedSourceCommit:'a'.repeat(40),audioSha256:'b'.repeat(64),durationInFrames:846,audioOffsetFrames:LEAD,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,[165,304,623,787][i]])),previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:PREVIOUS_PNG_SHA,previousFrameCount:1594,previousLastEncodedFrame:1593,previousLastFrameDataUri:'data:image/png;base64,'+previous.toString('base64')};
 // Synthetic fixture deliberately never passes the real worker SHA validation.
 const composition=await selectComposition({...common,id:COMPOSITION,inputProps:props});
 assert.equal(composition.durationInFrames,846);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 const hashes=new Set();
 const frames=[0,17,18,24,30,36,42,48,53,54,90,164,190,303,330,622,650,690,786,814,845];
 const count=(rgb,left,top,right,bottom,predicate)=>{let n=0;for(let y=top;y<bottom;y++)for(let x=left;x<right;x++){const i=(y*1920+x)*3;if(predicate(rgb[i],rgb[i+1],rgb[i+2]))n++;}return n;};
 const white=(r,g,b)=>r>165&&g>165&&b>165&&Math.max(r,g,b)-Math.min(r,g,b)<65;
 const cyan=(r,g,b)=>g>130&&b>150&&g-r>40&&b-r>45;
 const amber=(r,g,b)=>r>150&&g>85&&r-b>45;
 for(const frame of frames){
  const output=path.join(dir,frame+'.png');await renderStill({...common,composition,inputProps:props,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  const rgb=pixels(output),hash=digest(rgb);assert.equal(rgb.length,1920*1080*3);
  if(frame<=17)assert.equal(hash,priorPixels,'exact synthetic predecessor pixels at '+frame);
  if(frame>=18&&frame<=53)hashes.add(hash);
  if(frame===190){
   assert.ok(count(rgb,980,260,1820,620,white)>3000,'terminal labels absent');
   assert.ok(count(rgb,1200,385,1790,465,cyan)>500,'semantic cyan chip-check label absent');
   assert.ok(count(rgb,700,400,940,425,cyan)<20&&count(rgb,700,455,940,480,cyan)<20,'decorative off-shaft energy rails present');
   assert.ok(count(rgb,660,433,980,447,white)>500,'straight local system arrow absent');
   assert.ok(count(rgb,100,260,660,620,amber)>100,'realistic card chip not present in the left lane');
  }
  if(frame===330){
   assert.ok(count(rgb,100,780,1820,905,amber)>2000,'payment authorization distinction absent');
   assert.ok(count(rgb,980,530,1820,620,amber)<100,'duplicate boundary label must be absent');
  }
  if(frame===690){
   for(const [left,right] of [[100,560],[730,1190],[1360,1820]])assert.ok(count(rgb,left,780,right,904,white)>1000,'certificate node text absent');
   assert.ok(count(rgb,560,835,730,849,white)>350,'straight CA to issuer arrow absent');
   assert.ok(count(rgb,1190,835,1360,849,white)>350,'straight issuer to chip arrow absent');
  }
  if(frame===814){
   assert.ok(count(rgb,400,945,1520,1030,amber)>500,'RSA explanation absent');
   assert.ok(count(rgb,980,530,1820,620,amber)>500,'separate authorization distinction lost');
  }
  if(frame===845){
   // Capture an actual browser-rendered fixture, not a generated concept.
   const pixel=(x,y)=>Array.from(rgb.subarray((y*1920+x)*3,(y*1920+x)*3+3));
   const hi=pixel(1018,301),lo=pixel(1018,460);
   assert.ok(hi[1]>lo[1]+8&&hi[2]>lo[2]+8,'flat terminal header must remain distinct from body');
   assert.ok(count(rgb,120,810,200,880,white)>100,'key icon absent');
   assert.ok(count(rgb,750,810,830,880,white)>100,'certificate icon absent');
   assert.ok(count(rgb,1380,810,1460,880,white)>100,'chip icon absent');
   const jpeg=path.join(dir,'v5-native-preview.jpg');
   ff(['-i',output,'-vf','scale=960:540','-frames:v','1','-q:v','5',jpeg]);
   const encoded=(await readFile(jpeg)).toString('base64');
   const parts=encoded.match(/.{1,1400}/g)||[];
   console.log('EP0072_SHOT03_V5_NATIVE_PREVIEW_META parts='+parts.length+' sha256='+digest(await readFile(jpeg))+' palette='+JSON.stringify(AT_PREMIUM_PALETTE)+' sampled='+JSON.stringify({hi,lo}));
   for(let i=0;i<parts.length;i++)console.log('EP0072_SHOT03_V5_NATIVE_PREVIEW '+(i+1)+'/'+parts.length+' '+parts[i]);
  }
  console.log('EP0072_SHOT03_NATIVE_FIXTURE_FRAME_PASS '+frame+' '+hash);
 }
 assert.ok(hashes.size>=6,'cinematic transition does not move');
 console.log('EP0072_SHOT03_NATIVE_SYNTHETIC_PIXELS_PASS '+frames.length+'/'+frames.length);
}finally{await rm(dir,{recursive:true,force:true});}
