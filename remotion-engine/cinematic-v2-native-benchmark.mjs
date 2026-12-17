// Isolated build runner. No database, worker claims, uploads, private media or voice.
import {bundle} from '@remotion/bundler';
import {selectComposition,renderStill,renderMedia} from '@remotion/renderer';
import {mkdtemp,readFile,rm,stat} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
const dir=await mkdtemp(path.join(tmpdir(),'at-cinematic-v2-'));
const sha=b=>createHash('sha256').update(b).digest('hex');
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:9*1024*1024});
function emit(tag,frame,b){const s=b.toString('base64'),chunks=s.match(/.{1,1200}/g)||[];console.log(tag+'_META frame='+frame+' parts='+chunks.length+' bytes='+b.length+' sha256='+sha(b));for(let i=0;i<chunks.length;i++)console.log(tag+' '+frame+' '+(i+1)+'/'+chunks.length+' '+chunks[i]);}
try{
 const started=Date.now();
 const serveUrl=await bundle({entryPoint:path.resolve('src/cinematic-v2/index.tsx'),outDir:path.join(dir,'bundle')});
 const common={serveUrl,browserExecutable:process.env.CHROMIUM_PATH||'/app/chromium-software-webgl.sh',timeoutInMilliseconds:120000,logLevel:'warn'};
 const comp=await selectComposition({...common,id:'AT-Cinematic-V2-Outlook-Benchmark'});
 assert.equal(comp.durationInFrames,360);assert.equal(comp.fps,30);assert.equal(comp.width,1920);assert.equal(comp.height,1080);
 const frames=[0,72,120,165,245,359],hashes=[];
 for(const frame of frames){
  const t=Date.now(),out=path.join(dir,frame+'.png');await renderStill({...common,composition:comp,frame,output:out,imageFormat:'png'});
  const data=await readFile(out);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  const rgb=ff(['-i',out,'-f','rawvideo','-pix_fmt','rgb24','-']);assert.equal(rgb.length,1920*1080*3);
  const hash=sha(rgb);hashes.push(hash);
  let bright=0,hardware=0;for(let i=0;i<rgb.length;i+=3){if(rgb[i]>150&&rgb[i+1]>150&&rgb[i+2]>150)bright++;}
  for(let y=375;y<535;y++)for(let x=720;x<1460;x++){const i=(y*1920+x)*3;if(rgb[i]>45&&rgb[i+1]>55&&rgb[i+2]>65)hardware++;}
  assert.ok(bright>2000,'type or visible objects missing');assert.ok(hardware>15000,'hardware not rendered');
  console.log('AT_CINEMATIC_V2_NATIVE_STILL_PASS frame='+frame+' pngSha='+sha(data)+' pixelSha='+hash+' renderMs='+(Date.now()-t)+' hardwarePixels='+hardware);
  const jpeg=path.join(dir,frame+'.jpg');ff(['-i',out,'-vf','scale=960:540','-frames:v','1','-q:v','5',jpeg]);emit('AT_CINEMATIC_V2_JPEG',frame,await readFile(jpeg));
 }
 assert.equal(new Set(hashes).size,frames.length);
 const repeat=path.join(dir,'repeat.png');await renderStill({...common,composition:comp,frame:165,output:repeat,imageFormat:'png'});
 assert.equal(sha(ff(['-i',repeat,'-f','rawvideo','-pix_fmt','rgb24','-'])),hashes[3],'same frame deterministic pixels');
 console.log('AT_CINEMATIC_V2_NATIVE_STILLS_PASS 6/6 deterministicRepeat=PASS elapsedMs='+(Date.now()-started));
 const preview=await selectComposition({...common,id:'AT-Cinematic-V2-Outlook-Preview'}),mp4=path.join(dir,'benchmark.mp4'),t=Date.now();
 await renderMedia({...common,composition:preview,codec:'h264',outputLocation:mp4,scale:1/3,concurrency:1,crf:30,muted:true});
 const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-show_entries','stream=codec_type,codec_name,width,height,r_frame_rate,nb_read_frames:format=duration','-of','json',mp4],{encoding:'utf8'}));
 assert.equal(probe.streams.length,1);const v=probe.streams[0];assert.equal(v.codec_name,'h264');assert.equal(v.width,640);assert.equal(v.height,360);assert.equal(v.nb_read_frames,'180');assert.ok(Math.abs(Number(probe.format.duration)-12)<.1);
 const bytes=await readFile(mp4);console.log('AT_CINEMATIC_V2_PREVIEW_PASS '+JSON.stringify({bytes:bytes.length,sha256:sha(bytes),renderMs:Date.now()-t,probe}));
 if(bytes.length<=300000)emit('AT_CINEMATIC_V2_MP4',0,bytes);else console.log('AT_CINEMATIC_V2_PREVIEW_TRANSFER_LIMIT bytes='+bytes.length);
}finally{await rm(dir,{recursive:true,force:true});}
