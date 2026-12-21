// Native build-only synthetic fixture. No production media, queue, voice or publication.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {COMPOSITION,PACKAGE,SOURCE,NARRATION,VISUAL_CONTRACT,PREVIOUS_RENDER,PREVIOUS_COMMIT,PREVIOUS_VIDEO_SHA,PREVIOUS_FRAMES,IDS,LEAD} from './src/episodes/ep0072/shot04Timing.ts';
const dir=await mkdtemp(path.join(tmpdir(),'shot04-native-'));
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:8*1024*1024});
const sha=bytes=>createHash('sha256').update(bytes).digest('hex');
const pixels=file=>ff(['-i',file,'-f','rawvideo','-pix_fmt','rgb24','-']);
const common={serveUrl:path.resolve('build'),browserExecutable:process.env.CHROMIUM_PATH||'/app/chromium-software-webgl.sh',timeoutInMilliseconds:120000,logLevel:'warn'};
try{
 const predecessor=path.join(dir,'synthetic-only.png');
 ff(['-f','lavfi','-i','color=c=0x203040:s=1920x1080','-frames:v','1','-c:v','png','-threads','1',predecessor]);
 const previous=await readFile(predecessor), priorPixels=sha(pixels(predecessor));
 const props={episodeKey:'EP0072',shotKey:'SHOT04',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:VISUAL_CONTRACT,renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:'00000000-0000-4000-8000-000000000001',expectedSourceCommit:'a'.repeat(40),audioSha256:'b'.repeat(64),durationInFrames:1800,audioOffsetFrames:LEAD,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,[165,320,650,1020,1280,1620][i]])),previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:sha(previous),previousFrameCount:PREVIOUS_FRAMES,previousLastEncodedFrame:PREVIOUS_FRAMES-1,previousLastFrameDataUri:'data:image/png;base64,'+previous.toString('base64')};
 const composition=await selectComposition({...common,id:COMPOSITION,inputProps:props});
 assert.equal(composition.durationInFrames,1800);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 const frames=[0,17,18,24,30,36,42,48,53,54,190,345,675,1080,1310,1645,1799],hashes=new Set();
 const count=(rgb,left,top,right,bottom,predicate)=>{let n=0;for(let y=top;y<bottom;y++)for(let x=left;x<right;x++){const i=(y*1920+x)*3;if(predicate(rgb[i],rgb[i+1],rgb[i+2]))n++;}return n;};
 const white=(r,g,b)=>r>165&&g>165&&b>165&&Math.max(r,g,b)-Math.min(r,g,b)<65;
 const cyan=(r,g,b)=>g>130&&b>150&&g-r>40&&b-r>45;
 const amber=(r,g,b)=>r>150&&g>85&&r-b>45;
 for(const frame of frames){
  const output=path.join(dir,frame+'.png');await renderStill({...common,composition,inputProps:props,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  const rgb=pixels(output),hash=sha(rgb);assert.equal(rgb.length,1920*1080*3);
  if(frame<=17)assert.equal(hash,priorPixels,'exact synthetic predecessor pixels at '+frame);
  if(frame>=18&&frame<=53)hashes.add(hash);
  if(frame>=190){
   assert.ok(count(rgb,100,260,660,620,amber)>100,'realistic card chip absent');
   assert.ok(count(rgb,1290,575,1750,623,white)>350,'terminal label absent');
   assert.ok(count(rgb,110,779,670,820,amber)>150,'private key caption absent');
  }
  if(frame===345)assert.ok(count(rgb,640,386,1280,425,cyan)>150,'signature label absent');
  if(frame===675)assert.ok(count(rgb,1170,632,1870,670,cyan)>150,'public key caption absent');
  if(frame===1080){assert.ok(count(rgb,640,331,1280,370,cyan)>150,'challenge label absent');assert.ok(count(rgb,640,459,1280,498,cyan)>150,'signed proof label absent');}
  if(frame===1310)assert.ok(count(rgb,665,797,1835,855,amber)>250,'stale response contrast absent');
  if(frame===1799){assert.ok(count(rgb,665,797,1835,855,cyan)>250,'authenticity and confidentiality title absent');assert.ok(count(rgb,665,873,1835,915,white)>200,'authenticity and confidentiality caption absent');}
  if([190,345,675,1080,1310,1799].includes(frame)){
   const jpeg=path.join(dir,frame+'.jpg');ff(['-i',output,'-vf','scale=960:540','-frames:v','1','-q:v','5',jpeg]);
   const bytes=await readFile(jpeg),parts=bytes.toString('base64').match(/.{1,1200}/g)||[];
   console.log('EP0072_SHOT04_SYNTHETIC_PREVIEW_META frame='+frame+' parts='+parts.length+' bytes='+bytes.length+' sha256='+sha(bytes));
   for(let i=0;i<parts.length;i++)console.log('EP0072_SHOT04_SYNTHETIC_PREVIEW '+frame+' '+(i+1)+'/'+parts.length+' '+parts[i]);
  }
  console.log('EP0072_SHOT04_NATIVE_FIXTURE_FRAME_PASS '+frame+' '+hash);
 }
 assert.ok(hashes.size>=6,'cinematic transition does not move');
 console.log('EP0072_SHOT04_NATIVE_SYNTHETIC_PIXELS_PASS '+frames.length+'/'+frames.length);
}finally{await rm(dir,{recursive:true,force:true});}
