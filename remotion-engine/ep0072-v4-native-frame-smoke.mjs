import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
// Build-only synthetic stills: no approved audio, production requests or movie rendering.
const dir=await mkdtemp(path.join(tmpdir(),'ep0072-v7-'));
const inputProps={episodeKey:'EP0072',shotKey:'SHOT01',packageId:'9dac04aa-6177-4a24-8f82-3b76d9242c68',durationInFrames:929,sourceSha256:'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b',narrationSha256:'1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029',visualSha256:'358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f',expectedSourceCommit:'a'.repeat(40),audioSha256:'b'.repeat(64),voiceTakeId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previewOnly:false,directorCpuApproved:true,cueFrames:Object.fromEntries([12,94,210,345,480,620,740,850].map((f,i)=>['SHOT01-B0'+(i+1),f]))};
const serveUrl=path.resolve('build'),browserExecutable='/app/chromium-software-webgl.sh';
try{
 const composition=await selectComposition({serveUrl,id:'EP0072-SHOT01-P2-V4-VISUAL',inputProps,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
 assert.equal(composition.durationInFrames,929);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 for(const frame of [65,66,67,150,170,290,358,382,396,422,430,575,755,862,874,887,902,919,928]){
  const output=path.join(dir,frame+'.png');
  await renderStill({composition,serveUrl,inputProps,browserExecutable,frame,output,imageFormat:'png',timeoutInMilliseconds:120000,logLevel:'warn'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  assert.ok(data.length>10000,'unexpected tiny PNG');
  console.log('EP0072_V7_NATIVE_STILL_PASS frame='+frame+' 1920x1080 bytes='+data.length);
 }
 console.log('EP0072_V7_NATIVE_STILL_PASS 19/19 synthetic input only');
}finally{await rm(dir,{recursive:true,force:true});}
