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
 // V8: native H264 output, all seven phases, plus paired movement and
 // no-packet controls. Positions below are independent golden expectations
 // in the fixed 1536x864 design space for the synthetic cues above.
 const motionCases=[
  {name:'single-proof',first:337,second:361,control:416,packets:[{from:[768,529.1],to:[768,452.9],direction:'up'}]},
  {name:'three-card-proof',first:670,second:680,control:749,packets:[
   {from:[521.2,437],to:[645.9,437],direction:'right'},
   {from:[768,531.3],to:[768,491.5],direction:'up'},
   {from:[1060,543.9],to:[1060,466],direction:'up'}]},
  {name:'fresh-request',first:1030,second:1045,control:1116,packets:[{from:[768,436.6],to:[768,520.9],direction:'down'}]},
 ];
 const samples=new Map();
 const motionFrames=new Set(motionCases.flatMap(c=>[c.first,c.second,c.control]));
 // Retain every original frame check. These six extra frames prove the
 // actual visible movement of both message types and all three card paths.
 props.scenePlan=syntheticSimpleProofPlan();
 for(const frame of [100,220,337,361,375,416,670,680,749,1030,1045,1116,1376,1700]){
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
  if(motionFrames.has(frame))samples.set(frame,rgb);
  if(frame===1376)assert.ok(region(1076,145,5,35,(r,g,b)=>r>170&&r>g+35)>.14,'V8 stale proof rejection visible');
  console.log('V8_SIMPLE_PROOF_NATIVE_FRAME_PASS '+JSON.stringify({frame}));
  await rm(output);
 }
 // Measure new bright pixels on the packet's horizontal outline and its
 // white label, not a dot on the rail or the pre-existing static Proof badge.
 // Comparing both the other time sample and the no-packet control rejects
 // static geometry, invisible movement, and identical/frozen output.
 function motionInk(image,other,control,x,y,w,h,kind){
  let n=0,total=0;
  for(let j=Math.round(y*1.25);j<Math.round((y+h)*1.25);j++)
   for(let i=Math.round(x*1.25);i<Math.round((x+w)*1.25);i++){
    const k=(j*1920+i)*3,r=image[k],g=image[k+1],b=image[k+2];
    const visible=kind==='outline'?g>115&&b>115&&g>r+35:
      r>115&&g>130&&b>140&&Math.max(r,g,b)-Math.min(r,g,b)<70;
    const brighter=ref=>r+g+b-ref[k]-ref[k+1]-ref[k+2]>45;
    if(visible&&brighter(control)&&(!other||brighter(other)))n++;
    total++;
   }
  return n/total;
 }
 function packetEvidence(image,other,control,[x,y]){
  // Avoid the fixed vertical rail; either straight horizontal edge can
  // prove the outline if the other happens to cross a stationary badge.
  const outline=Math.max(...[-22,22].map(d=>motionInk(image,other,control,x-40,y+d-2.5,65,5,'outline')));
  const label=motionInk(image,null,control,x-26,y-12,94,23,'label');
  return {outline,label};
 }
 for(const test of motionCases){
  const first=samples.get(test.first),second=samples.get(test.second),control=samples.get(test.control);
  assert.ok(first&&second&&control,'missing native motion sample '+test.name);
  for(const [index,packet] of test.packets.entries()){
   const [x0,y0]=packet.from,[x1,y1]=packet.to;
   assert.ok(packet.direction==='up'?y0-y1>25:packet.direction==='down'?y1-y0>25:x1-x0>25,'golden route must move in expected direction');
   const before=packetEvidence(first,second,control,packet.from),after=packetEvidence(second,first,control,packet.to);
   assert.ok(before.outline>.13&&after.outline>.13,test.name+' packet '+index+' visible translated outline '+JSON.stringify({before,after}));
   assert.ok(before.label>.018&&after.label>.018,test.name+' packet '+index+' visible label ink '+JSON.stringify({before,after}));
   assert.equal(packetEvidence(first,first,control,packet.from).outline,0,'frozen output must not count as motion');
   assert.equal(packetEvidence(control,second,control,packet.from).outline,0,'static baseline must not count as packet');
   console.log('V8_NATIVE_PACKET_MOTION_PASS '+JSON.stringify({name:test.name,index,frames:[test.first,test.second],direction:packet.direction,from:packet.from,to:packet.to,before,after}));
  }
 }
 // Native layout correction QA: keep the original V8 frame tests above,
 // and exercise the full allowed width range and the recommended correction.
 // The verified state uses the longest affected label, at unchanged font size.
 for(const resultWidth of [340,360,400]){
  props.scenePlan={...syntheticSimpleProofPlan(),resultWidth};
  let lastProgress=5;
  await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
   sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[416,416],onProgress:n=>{lastProgress=n;}});
  assert.equal(lastProgress,89);
  const rgb=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
  assert.equal(rgb.length,1920*1080*3);
  const edge=1078+resultWidth;
  let lastX=-1,labelPixels=0,borderPixels=0,borderTotal=0;
  for(let y=Math.round(145*1.25);y<Math.round(182*1.25);y++){
   for(let x=Math.round(1198*1.25);x<Math.round((edge-4)*1.25);x++){
    const k=(y*1920+x)*3,r=rgb[k],g=rgb[k+1],b=rgb[k+2];
    if(r>160&&g>160&&b>160&&Math.max(r,g,b)-Math.min(r,g,b)<65){lastX=Math.max(lastX,x);labelPixels++;}
   }
   for(let x=Math.round((edge-2.5)*1.25);x<Math.round((edge+2.5)*1.25);x++){
    const k=(y*1920+x)*3,r=rgb[k],g=rgb[k+1],b=rgb[k+2];
    if(g>140&&g>r+45&&b>100)borderPixels++;borderTotal++;
   }
  }
  assert.ok(labelPixels>80&&lastX/1.25<=edge-24,'V8 result label must have at least 24 design pixels right padding');
  assert.ok(borderPixels/borderTotal>.15,'V8 widened container must have the visible verified border');
  console.log('V8_RESULT_WIDTH_NATIVE_PASS '+JSON.stringify({resultWidth,labelPixels,rightPadding:edge-lastX/1.25,borderRatio:borderPixels/borderTotal}));
  await rm(output);
 }
}finally{await rm(dir,{recursive:true,force:true});}
