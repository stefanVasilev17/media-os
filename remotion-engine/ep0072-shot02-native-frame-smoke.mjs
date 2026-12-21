import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {requireTimeline,shot02State} from './src/episodes/ep0072/shot02Timing.ts';
import {shot02Layout,layoutViolations,presentationFor,RSA_BADGE,motionWindow} from './src/episodes/ep0072/shot02Layout.ts';
const dir=await mkdtemp(path.join(tmpdir(),'ep0072-shot02-'));
const serveUrl=path.resolve('build'), browserExecutable='/app/chromium-software-webgl.sh';
const common={serveUrl,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'};
const base={episodeKey:'EP0072',packageId:'9dac04aa-6177-4a24-8f82-3b76d9242c68',sourceSha256:'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b',expectedSourceCommit:'a'.repeat(40),audioSha256:'b'.repeat(64),voiceTakeId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previewOnly:false,directorCpuApproved:true};
try{
 const p1={...base,shotKey:'SHOT01',durationInFrames:929,narrationSha256:'1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029',visualSha256:'358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f',cueFrames:Object.fromEntries([12,94,210,345,480,620,740,850].map((x,i)=>['SHOT01-B0'+(i+1),x]))};
 const previous=path.join(dir,'previous.png');
 const c1=await selectComposition({...common,id:'EP0072-SHOT01-P2-V4-VISUAL',inputProps:p1});
 await renderStill({...common,composition:c1,inputProps:p1,frame:928,output:previous,imageFormat:'png'});
 const p2={...base,shotKey:'SHOT02',durationInFrames:1830,narrationSha256:'f7fd6205809fff6f0d598ec4a9e09db6ddf0a9564c8dd49dfffb7c96ab135664',visualContract:'P1-C03-V1',renderPurpose:'DIRECTOR_REVIEW',previousRenderId:'f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4',previousSourceCommit:'8c17ae141f970610c1299475aab00ca82458b91e',previousVideoSha256:'c'.repeat(64),previousFrameCount:929,previousLastEncodedFrame:928,previousLastFrameDataUri:'data:image/png;base64,'+(await readFile(previous)).toString('base64'),cueFrames:Object.fromEntries([0,320,350,760,1105,1320,1530,1620].map((x,i)=>['SHOT02-B0'+(i+1),x])),detailFrames:Object.fromEntries(['account','terminal','provider','acquiring','network','issuer','decision','connect','failure','questions','genuine','allow','declined','settlement','later','chip','rsa'].map((x,i)=>[x,[90,200,320,400,480,590,760,830,910,1080,1130,1220,1320,1530,1570,1650,1800][i]]))};
 assert.equal(motionWindow(100,100,150),0);assert.ok(motionWindow(108,100,150)>0&&motionWindow(108,100,150)<1);assert.equal(motionWindow(120,100,150),1);assert.equal(motionWindow(149,100,150),0);
 const c2=await selectComposition({...common,id:'EP0072-SHOT02-P1-C03-V1-VISUAL',inputProps:p2});
 assert.equal(c2.durationInFrames,1830);
 // The synthetic 1830-frame build fixture and a 1594-frame compressed fixture are
 // deliberately NOT production provider cues. Exhaust every frame in both.
 for(const duration of [1830,1594]){
  const scale=duration/1830;
  const remap=m=>Object.fromEntries(Object.entries(m).map(([k,v])=>[k,Math.floor(v*scale)]));
  const timeline=requireTimeline(remap(p2.cueFrames),remap(p2.detailFrames),duration);
  for(let f=0;f<duration;f++){const state=shot02State(f,timeline);assert.deepEqual(layoutViolations(state),[],'V2.1 geometry at '+duration+':'+f);const p=presentationFor(f,timeline);assert.ok(p.footerOpacity>=0&&p.footerOpacity<=1);if(f>=timeline.detailFrames.chip)assert.equal(p.approved,false,'no stale approval during chip phase');if(f===timeline.detailFrames.chip-1)assert.equal(p.settlementOpacity,0);if(f===duration-1)assert.equal(p.footerOpacity,0);for(const key of ['titleOpacity','approvalMotion','boundaryMotion','authenticationMotion','authorizationMotion','settlementOpacity','rsaMotion','responseMotion','portMotion']){assert.ok(p[key]>=0&&p[key]<=1);if(f>0)assert.ok(Math.abs(p[key]-presentationFor(f-1,timeline)[key])<=.75,'discontinuous motion '+key+' at '+f);}if(f>=timeline.detailFrames.chip)assert.equal(p.approvalMotion,0);}
  console.log('EP0072_SHOT02_V2_ALL_FRAME_LAYOUT_PASS '+duration+'/'+duration+' synthetic fixture');
 }
 const timeline=requireTimeline(p2.cueFrames,p2.detailFrames,p2.durationInFrames);
 const frames=[...new Set([0,16,90,200,260,319,320,350,400,480,550,590,759,760,800,910,940,1079,1080,1100,1130,1220,1250,1319,1320,1350,1529,1530,1555,768,776,918,1138,1146,1228,1539,...Array.from({length:15},(_,i)=>1642+i),1674,1700,1799,1800,1810,1824,1828,1829])].sort((a,b)=>a-b);
 const evidence=new Set([200,760,768,776,910,918,940,1130,1138,1146,1220,1228,1250,1350,1530,1539,1555,1649,1650,1651,1700,1800,1810,1829]);
 const hashes=new Set();
 const pixels=output=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-i',output,'-vf','scale=960:540','-f','rawvideo','-pix_fmt','rgb24','-'],{maxBuffer:2*1024*1024});
 function count(rgb,rect,predicate){
  let n=0;for(let y=Math.max(0,Math.floor(rect.top/2));y<Math.min(540,Math.ceil(rect.bottom/2));y++)for(let x=Math.max(0,Math.floor(rect.left/2));x<Math.min(960,Math.ceil(rect.right/2));x++){
   const i=(y*960+x)*3;if(predicate(rgb[i],rgb[i+1],rgb[i+2]))n++;
  }return n;
 }
 const bright=(r,g,b)=>r>164&&g>170&&b>175&&Math.max(r,g,b)-Math.min(r,g,b)<65;
 const cyan=(r,g,b)=>b>130&&g>115&&g-r>40&&b-r>45;
 const green=(r,g,b)=>g>145&&g-r>55&&g>b+18;
 const orange=(r,g,b)=>r>175&&g>90&&r-g>30&&g-b>18;
 for(const frame of frames){
  const output=path.join(dir,frame+'.png');await renderStill({...common,composition:c2,inputProps:p2,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);assert.ok(data.length>10000);hashes.add(createHash('sha256').update(data).digest('hex'));
  if(frame===0)assert.equal(createHash('sha256').update(data).digest('hex'),createHash('sha256').update(await readFile(previous)).digest('hex'),'native frame 0 must match the synthetic predecessor exactly');
  if(evidence.has(frame)){
   // Export only small synthetic build stills, not actual private production video or voice.
   const jpeg=execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-i',output,'-vf','scale=640:360','-frames:v','1','-c:v','mjpeg','-q:v','8','-f','image2pipe','-'],{maxBuffer:2*1024*1024}).toString('base64');
   const chunks=jpeg.match(/.{1,1500}/g);
   chunks.forEach((chunk,i)=>console.log('EP0072_SHOT02_V2_EVIDENCE '+frame+' '+(i+1)+'/'+chunks.length+' '+chunk));
   const rgb=pixels(output),state=shot02State(frame,timeline),l=shot02Layout(state);
   if(presentationFor(frame,timeline).titleOpacity>.9)assert.ok(count(rgb,{left:96,top:110,right:1824,bottom:205},bright)>250,'title glyph visibility '+frame);
   if(presentationFor(frame,timeline).footerOpacity>.9)assert.ok(count(rgb,{left:84,top:908,right:1836,bottom:1004},bright)>200,'footer glyph visibility '+frame);
   if(frame===1829)assert.ok(count(rgb,{left:84,top:908,right:1836,bottom:1004},bright)<25,'footer must exit with final message');
   if(frame>=1649&&frame<=1651)assert.ok(count(rgb,{left:1450,top:724,right:1816,bottom:796},green)<100,'stale APPROVED flash '+frame);
   if(frame===1250||frame===1350){
    assert.ok(count(rgb,{left:104,top:868,right:1816,bottom:878},cyan)<20,'comparison extends to old lower edge');
    assert.ok(count(rgb,{left:104,top:868,right:1816,bottom:878},orange)<20,'comparison extends to old lower edge');
   }
   if(frame===1829){assert.ok(count(rgb,RSA_BADGE,orange)>600,'prominent RSA heading missing');assert.ok(count(rgb,RSA_BADGE,bright)>300,'RSA explanation missing');}
   if(frame===940||frame===1250){
    assert.equal(l.visible.filter(Boolean).length,5);
    assert.ok(count(rgb,l.hardware[0],bright)>50,'POS display glyphs missing '+frame);
    assert.ok(count(rgb,l.hardware[0],green)>35,'POS approved icon missing '+frame);
    assert.ok(count(rgb,l.hardware[0],(r,g,b)=>r>35||g>45||b>55)>500,'POS body missing '+frame);
    for(const box of l.labelBoxes)assert.ok(count(rgb,box,bright)>30,'node label missing '+frame+' '+JSON.stringify(box));
    assert.ok(count(rgb,{left:150,top:250,right:1780,bottom:620},cyan)>100,'request illumination');
    assert.ok(count(rgb,{left:150,top:250,right:1780,bottom:620},green)>100,'response illumination');
   }
   if(frame===940){assert.ok(count(rgb,{left:568,top:744,right:1302,bottom:820},orange)>100,'boundary badge');assert.ok(count(rgb,{left:1450,top:724,right:1816,bottom:796},green)>100,'approval badge');}
   if(frame===1250){assert.ok(count(rgb,{left:104,top:686,right:960,bottom:800},cyan)>100,'authentication heading');assert.ok(count(rgb,{left:960,top:686,right:1816,bottom:800},orange)>100,'authorization heading');}
   if(frame===1700){assert.ok(count(rgb,l.chipBounds,(r,g,b)=>r>90&&g>70&&r>b+22&&g>b+12)>300,'gold chip visible');assert.ok(count(rgb,l.callout,bright)>100,'EMV label visible');}
   console.log('EP0072_SHOT02_V2_NATIVE_PIXEL_GATES_PASS frame='+frame);
  }
  console.log('EP0072_SHOT02_C03_NATIVE_STILL_PASS frame='+frame+' 1920x1080 bytes='+data.length);
 }
 assert.ok(hashes.size>=25,'expected substantial state evolution across native stills');
 console.log('EP0072_SHOT02_V2_NATIVE_STILLS_PASS '+frames.length+'/'+frames.length+' SYNTHETIC_BUILD_ONLY');

}finally{await rm(dir,{recursive:true,force:true});}
