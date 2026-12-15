// Isolated native pixels only: no production media, credentials, queue or paid calls.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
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
 const props={episodeKey:'EP0072',shotKey:'SHOT03',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:'LOCAL-TRUST-V1',renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:'00000000-0000-4000-8000-000000000001',expectedSourceCommit:'a'.repeat(40),audioSha256:'b'.repeat(64),durationInFrames:655,audioOffsetFrames:LEAD,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,55+i*120])),previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:PREVIOUS_PNG_SHA,previousFrameCount:1594,previousLastEncodedFrame:1593,previousLastFrameDataUri:'data:image/png;base64,'+previous.toString('base64')};
 // Synthetic fixture deliberately never passes the real worker SHA validation.
 const composition=await selectComposition({...common,id:COMPOSITION,inputProps:props});
 assert.equal(composition.durationInFrames,655);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 const hashes=new Set();
 const frames=[0,17,18,24,30,36,42,48,53,54,79,199,319,439,654];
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
  if(frame===79){
   assert.ok(count(rgb,670,220,1170,930,white)>3000,'terminal labels absent');
   assert.ok(count(rgb,670,220,1170,930,cyan)>500,'terminal technical rails absent');
   assert.ok(count(rgb,100,260,540,525,amber)>100,'realistic card chip not present in the left lane');
  }
  if(frame===439){
   assert.ok(count(rgb,1280,220,1840,400,amber)>500,'authorization distinction absent');
   assert.ok(count(rgb,1280,430,1840,930,white)>2500,'certificate lineage absent');
   assert.ok(count(rgb,700,875,1140,913,amber)>100,'RSA label absent');
  }
  console.log('EP0072_SHOT03_NATIVE_FIXTURE_FRAME_PASS '+frame+' '+hash);
 }
 assert.ok(hashes.size>=6,'cinematic transition does not move');
 console.log('EP0072_SHOT03_NATIVE_SYNTHETIC_PIXELS_PASS '+frames.length+'/'+frames.length);
}finally{await rm(dir,{recursive:true,force:true});}
