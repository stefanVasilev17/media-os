// Build-only exercise of the standard reviewed-scene render process.
// Synthetic props, no production queue, credentials, voice or video storage.
import {renderReviewedScene} from './reviewed-scene-render.mjs';
import {syntheticHighFidelityArchitecturePlan,syntheticCinematicArchitecturePlan,syntheticLuxuryArchitecturePlan,syntheticReferenceArchitecturePlan,syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {COMPOSITION,PACKAGE,SOURCE,NARRATION,VISUAL_CONTRACT,PREVIOUS_RENDER,PREVIOUS_COMMIT,PREVIOUS_VIDEO_SHA,PREVIOUS_FRAMES,IDS,LEAD} from './src/episodes/ep0072/shot04Timing.ts';
const dir=await mkdtemp(path.join(tmpdir(),'reviewed-smoke-'));
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:8*1024*1024});
const sha='a'.repeat(40),id='00000000-0000-4000-8000-000000000001';
try{
 const predecessor=path.join(dir,'synthetic-only.png'),output=path.join(dir,'synthetic.mp4');
 ff(['-f','lavfi','-i','color=c=0x203040:s=1920x1080','-frames:v','1','-c:v','png','-threads','1',predecessor]);
 const previous=await readFile(predecessor);
 const props={episodeKey:'EP0072',shotKey:'SHOT04',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:VISUAL_CONTRACT,
  renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:id,sourceRevisionId:id,reviewedReleaseId:id,scenePlan:syntheticHighFidelityArchitecturePlan(),expectedSourceCommit:sha,audioSha256:'b'.repeat(64),
  durationInFrames:1800,audioOffsetFrames:LEAD,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,[165,320,650,1020,1280,1620][i]])),
  previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:createHash('sha256').update(previous).digest('hex'),
  previousFrameCount:PREVIOUS_FRAMES,previousLastEncodedFrame:PREVIOUS_FRAMES-1,previousLastFrameDataUri:'data:image/png;base64,'+previous.toString('base64')};
 for(const frame of [416,705,1045,1376]){
 let lastProgress=5;
 await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
  sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[frame,frame],onProgress:n=>{lastProgress=n;}});
 assert.equal(lastProgress,89,'trusted native frame progress must reach parent');
 const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json',output],{encoding:'utf8',timeout:20000})).streams[0];
 assert.equal(probe.codec_name,'h264');assert.equal(probe.width,1920);assert.equal(probe.height,1080);assert.equal(Number(probe.nb_read_frames),1);
 // A valid encoded frame alone is insufficient: verify the rendered card and
 // panel occupy their expected image regions, and the card has non-flat shading.
 const rgb=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
 assert.equal(rgb.length,1920*1080*3);
 const luma=(x,y)=>{let sum=0;for(let j=y-5;j<y+5;j++)for(let i=x-5;i<x+5;i++){const k=(j*1920+i)*3;sum+=.2126*rgb[k]+.7152*rgb[k+1]+.0722*rgb[k+2];}return sum/100;};
 const left=luma(110,390),right=luma(520,390),background=luma(50,390),panel=luma(655,635);
 assert.ok(Math.max(left,right)>background+8,'native card must be visible against background');
 assert.ok(Math.abs(left-right)>3,'card must show non-flat procedural finish');
 assert.ok(panel>background+3,'native service panel must be visible');
 console.log('V180_NATIVE_SURFACE_CHECK '+JSON.stringify({frame,left,right,background,panel}));
 await rm(output);console.log('DECLARATIVE_SCENE_NATIVE_FRAME_PASS frames=1 codec=h264 phaseFrame='+frame+' planVersion=4');
 }
 // V5 compatibility uses the identical admitted renderer, not a standalone benchmark.
 props.scenePlan=syntheticCinematicArchitecturePlan();
 for(const frame of [416,1376]){
  let lastProgress=5;
  await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
   sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[frame,frame],onProgress:n=>{lastProgress=n;}});
  assert.equal(lastProgress,89);
  const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json',output],{encoding:'utf8',timeout:20000})).streams[0];
  assert.equal(probe.codec_name,'h264');assert.equal(probe.width,1920);assert.equal(probe.height,1080);assert.equal(Number(probe.nb_read_frames),1);
  const rgb=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
  assert.equal(rgb.length,1920*1080*3);
  const luma=(x,y,r=3)=>{let sum=0;for(let j=y-r;j<y+r;j++)for(let i=x-r;i<x+r;i++){const k=(j*1920+i)*3;sum+=.2126*rgb[k]+.7152*rgb[k+1]+.0722*rgb[k+2];}return sum/(4*r*r);};
  const bg=luma(585,580),rail=luma(585,548,2),near=luma(585,556,2),left=luma(110,390),right=luma(520,390);
  assert.ok(rail>bg+18,'HDR proof rail is visible');
  assert.ok(near>bg+1,'HDR rail has visible off-core halo');
  assert.ok(Math.abs(left-right)>2,'native card must show procedural finish');
  console.log('V181_NATIVE_HDR_FRAME_PASS '+JSON.stringify({frame,bg,rail,near,left,right}));
  await rm(output);
 }
 // Essential V6 compatibility through the existing build-only reviewed renderer.
 props.scenePlan=syntheticLuxuryArchitecturePlan();
 for(const frame of [416,1376]){
  let lastProgress=5;
  await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
   sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[frame,frame],onProgress:n=>{lastProgress=n;}});
  assert.equal(lastProgress,89);
  const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json',output],{encoding:'utf8',timeout:20000})).streams[0];
  assert.equal(probe.codec_name,'h264');assert.equal(probe.width,1920);assert.equal(probe.height,1080);assert.equal(Number(probe.nb_read_frames),1);
  const rgb=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
  assert.equal(rgb.length,1920*1080*3);
  const luma=(x,y,r=3)=>{let sum=0;for(let j=y-r;j<y+r;j++)for(let i=x-r;i<x+r;i++){const k=(j*1920+i)*3;sum+=.2126*rgb[k]+.7152*rgb[k+1]+.0722*rgb[k+2];}return sum/(4*r*r);};
  const bg=luma(585,580),rail=luma(585,548,2),left=luma(110,390),right=luma(520,390);
  assert.ok(bg<65,'luxury background remains dark');
  assert.ok(rail>bg+10,'soft proof rail remains legible');
  assert.ok(Math.max(left,right)>bg,'native card surface is visible');
  console.log('V182_NATIVE_DARK_FRAME_PASS '+JSON.stringify({frame,bg,rail,left,right}));
  await rm(output);
 }
 // V7 approved reference: actual native output at each of the seven locked phases.
 // Test the same admitted composition, not a separately drawn reference bitmap.
 props.scenePlan=syntheticReferenceArchitecturePlan();
 for(const frame of [100,220,375,705,1040,1376,1700]){
  let lastProgress=5;
  await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
   sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[frame,frame],onProgress:n=>{lastProgress=n;}});
  assert.equal(lastProgress,89);
  const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json',output],{encoding:'utf8',timeout:20000})).streams[0];
  assert.equal(probe.codec_name,'h264');assert.equal(probe.width,1920);assert.equal(probe.height,1080);assert.equal(Number(probe.nb_read_frames),1);
  const rgb=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
  assert.equal(rgb.length,1920*1080*3);
  const luma=(x,y,r=2)=>{let sum=0;for(let j=y-r;j<y+r;j++)for(let i=x-r;i<x+r;i++){const k=(j*1920+i)*3;sum+=.2126*rgb[k]+.7152*rgb[k+1]+.0722*rgb[k+2];}return sum/(4*r*r);};
  const bg=luma(30,500),cardBorder=luma(80,438),moduleBorder=luma(592,500),footerBorder=luma(960,879),branchRail=luma(875,694);
  assert.ok(bg<65,'reference navy background');
  assert.ok(cardBorder>bg+12,'reference card panel stroke');
  assert.ok(moduleBorder>bg+12,'reference process module stroke');
  assert.ok(footerBorder>bg+12,'reference footer stroke');
  assert.ok(luma(188,460)>bg+35,'gold chip is visible');
  if(frame===705)assert.ok(branchRail>bg+30,'many cards share verifier in phase 3');
  console.log('V7_REFERENCE_NATIVE_FRAME_PASS '+JSON.stringify({frame,bg,cardBorder,moduleBorder,footerBorder,branchRail}));
  await rm(output);
 }
 // V8: same admitted native renderer. Seven phases and two distinct challenge packet positions.
 props.scenePlan=syntheticSimpleProofPlan();
 for(const frame of [100,220,375,749,1030,1045,1376,1700]){
  let lastProgress=5;
  await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
   sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[frame,frame],onProgress:n=>{lastProgress=n;}});
  assert.equal(lastProgress,89);
  const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json',output],{encoding:'utf8',timeout:20000})).streams[0];
  assert.equal(probe.codec_name,'h264');assert.equal(probe.width,1920);assert.equal(probe.height,1080);assert.equal(Number(probe.nb_read_frames),1);
  const rgb=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
  assert.equal(rgb.length,1920*1080*3);
  const region=(x,y,w,h,match)=>{let n=0,total=0;for(let j=Math.round(y*1.25);j<Math.round((y+h)*1.25);j++)for(let i=Math.round(x*1.25);i<Math.round((x+w)*1.25);i++){const k=(j*1920+i)*3;n+=match(rgb[k],rgb[k+1],rgb[k+2])?1:0;total++;}return n/total;};
  const gold=(r,g,b)=>r>150&&g>110&&r>b+55&&g>b+25;
  const cyan=(r,g,b)=>g>145&&b>145&&g>r+45;
  const dark=(r,g,b)=>r<35&&g<65&&b<90;
  assert.ok(region(20,300,75,75,dark)>.95,'V8 navy background');
  assert.ok(region(690,579,41,30,gold)>.35,'V8 central card gold chip visible');
  assert.ok(region(444,310,5,65,frame===1376?(r,g,b)=>r>170&&r>g+35:cyan)>.15,'V8 verifier border visible with the correct state color');
  if(frame===749){
   assert.ok(region(400,579,39,30,gold)>.35,'V8 independent first card chip');
   assert.ok(region(984,579,39,30,gold)>.35,'V8 independent third card chip');
   assert.ok(region(980,610,140,20,(r,g,b)=>b>r+25&&b>g+18&&r>12)>.3,'V8 purple card surface');
  }
  if(frame===1030||frame===1045){
   const t=((frame-1020)/96)/.38, eased=t*t*(3-2*t);
   const edge=410+144*eased+22;
   assert.ok(region(725,edge-2,28,4,cyan)>.18,'V8 visible moving Request packet lower border at expected position');
   const other=(frame===1030?1045:1030)-1020, u=(other/96)/.38;
   const otherEdge=410+144*u*u*(3-2*u)+22;
   assert.ok(region(725,otherEdge-2,28,4,cyan)<.18,'V8 packet moves rather than remaining fixed');
  }
  if(frame===1376)assert.ok(region(1076,145,5,35,(r,g,b)=>r>170&&r>g+35)>.14,'V8 stale proof rejection visible');
  console.log('V8_SIMPLE_PROOF_NATIVE_FRAME_PASS '+JSON.stringify({frame}));
  await rm(output);
 }
}finally{await rm(dir,{recursive:true,force:true});}
