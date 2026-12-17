// Build-only synthetic asset/scene inspection. No production queue or storage access.
import {bundle} from '@remotion/bundler';
import {selectComposition,renderStill,renderMedia} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
const dir=await mkdtemp(path.join(tmpdir(),'at-cinematic-v3-')),sha=b=>createHash('sha256').update(b).digest('hex');
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:9*1024*1024});
function emit(tag,id,b){const s=b.toString('base64'),chunks=s.match(/.{1,1200}/g)||[];console.log(tag+'_META id='+id+' parts='+chunks.length+' bytes='+b.length+' sha256='+sha(b));for(let i=0;i<chunks.length;i++)console.log(tag+' '+id+' '+(i+1)+'/'+chunks.length+' '+chunks[i]);}
try{
 const serveUrl=await bundle({entryPoint:path.resolve('src/cinematic-v3/index.tsx'),outDir:path.join(dir,'bundle')});
 const common={serveUrl,browserExecutable:process.env.CHROMIUM_PATH||'/app/chromium-software-webgl.sh',timeoutInMilliseconds:120000,logLevel:'warn'};
 const comp=await selectComposition({...common,id:'AT-Cinematic-V3-Outlook'}),hashes={},times=[];
 async function still(c,f,id,showcase=false){
  const t=Date.now(),out=path.join(dir,id+'.png');await renderStill({...common,composition:c,frame:f,output:out,imageFormat:'png'});
  const ms=Date.now()-t,data=await readFile(out),rgb=ff(['-i',out,'-f','rawvideo','-pix_fmt','rgb24','-']);
  assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);assert.equal(rgb.length,1920*1080*3);
  let bright=0,object=0;for(let y=250;y<850;y++)for(let x=200;x<1720;x++){const i=(y*1920+x)*3;if(rgb[i]>130&&rgb[i+1]>130&&rgb[i+2]>130)bright++;if(rgb[i]>65&&rgb[i+1]>70&&rgb[i+2]>75)object++;}
  assert.ok(bright>700,'visible object/text missing '+id);assert.ok(object>(showcase?18000:7000),'rendered detail missing '+id);
  assert.ok(ms<=12000,'native still performance budget '+ms);times.push(ms);hashes[id]=sha(rgb);
  console.log('AT_V3_STILL_PASS id='+id+' pngSha='+sha(data)+' pixelSha='+hashes[id]+' ms='+ms+' visiblePixels='+object);
  const jpeg=path.join(dir,id+'.jpg');ff(['-i',out,'-vf','scale=960:540','-frames:v','1','-q:v','5',jpeg]);emit('AT_V3_JPEG',id,await readFile(jpeg));
 }
 for(let i=0;i<5;i++){const c=await selectComposition({...common,id:'AT-Cinematic-V3-Asset-'+i});await still(c,12,'asset-'+i+'-a',true);await still(c,77,'asset-'+i+'-b',true);assert.notEqual(hashes['asset-'+i+'-a'],hashes['asset-'+i+'-b']);}
 for(const f of [0,120,165,245,359])await still(comp,f,'outlook-'+f);
 const repeat=path.join(dir,'repeat.png');await renderStill({...common,composition:comp,frame:165,output:repeat,imageFormat:'png'});
 assert.equal(sha(ff(['-i',repeat,'-f','rawvideo','-pix_fmt','rgb24','-'])),hashes['outlook-165'],'same frame deterministic pixels');
 console.log('AT_V3_NATIVE_STILLS_PASS 15/15 deterministicRepeat=PASS meanStillMs='+Math.round(times.reduce((a,b)=>a+b,0)/times.length));
 const preview=await selectComposition({...common,id:'AT-Cinematic-V3-Preview'}),mp4=path.join(dir,'benchmark.mp4'),t=Date.now();
 await renderMedia({...common,composition:preview,codec:'h264',outputLocation:mp4,scale:1/3,concurrency:1,crf:30,muted:true});
 const ms=Date.now()-t,probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-show_entries','stream=codec_type,codec_name,width,height,r_frame_rate,nb_read_frames:format=duration','-of','json',mp4],{encoding:'utf8'}));
 assert.equal(probe.streams.length,1);const v=probe.streams[0];assert.equal(v.codec_name,'h264');assert.equal(v.width,640);assert.equal(v.height,360);assert.equal(v.nb_read_frames,'180');assert.ok(Math.abs(Number(probe.format.duration)-12)<.1);assert.ok(ms<=180000,'preview performance budget');
 const bytes=await readFile(mp4);console.log('AT_V3_PREVIEW_PASS '+JSON.stringify({bytes:bytes.length,sha256:sha(bytes),renderMs:ms,probe}));
 if(bytes.length<=400000)emit('AT_V3_MP4','preview',bytes);else console.log('AT_V3_PREVIEW_TRANSFER_LIMIT bytes='+bytes.length);
}finally{await rm(dir,{recursive:true,force:true});}
