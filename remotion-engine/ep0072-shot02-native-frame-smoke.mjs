import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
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
 const c2=await selectComposition({...common,id:'EP0072-SHOT02-P1-C03-V1-VISUAL',inputProps:p2});
 assert.equal(c2.durationInFrames,1830);
 const hashes=new Set();
 for(const frame of [0,16,260,550,800,1250,1350,1555,1829]){
  const output=path.join(dir,frame+'.png');await renderStill({...common,composition:c2,inputProps:p2,frame,output,imageFormat:'png'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);assert.ok(data.length>10000);hashes.add(createHash('sha256').update(data).digest('hex'));
  console.log('EP0072_SHOT02_C03_NATIVE_STILL_PASS frame='+frame+' 1920x1080 bytes='+data.length);
 }
 assert.equal(hashes.size,9);console.log('EP0072_SHOT02_C03_NATIVE_STILLS_PASS 9/9 SYNTHETIC_BUILD_ONLY');
}finally{await rm(dir,{recursive:true,force:true});}
