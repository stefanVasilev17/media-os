import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
const dir=await mkdtemp(path.join(tmpdir(),'ep007-frame-smoke-'));
const inputProps={episodeKey:'EP007',shotKey:'SHOT01',durationInFrames:1133,sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104',expectedSourceCommit:'a'.repeat(40),voiceTakeId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previewOnly:false,directorCpuApproved:true,cueFrames:{S01_B01:30,S01_B02:105,S01_B03:180,S01_B04:300,S01_B05:405,S01_B06:555,S01_B07:735,S01_B08:855,S01_B09:960}};
const serveUrl=path.resolve('build'),browserExecutable='/app/chromium-software-webgl.sh';
try{
 const composition=await selectComposition({serveUrl,id:'EP007-SHOT01-RSA-TRUST-V1-VISUAL',inputProps,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
 assert.equal(composition.durationInFrames,1133);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 for(const frame of [0,60,130,320,390,425,450,470,495,525,555,960,1132]){
  const output=path.join(dir,frame+'.png');
  await renderStill({composition,serveUrl,inputProps,browserExecutable,frame,output,imageFormat:'png',timeoutInMilliseconds:120000,logLevel:'warn'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  console.log('EP007_FRAME_SMOKE_PASS frame='+frame+' 1920x1080');
 }
 console.log('EP007_NATIVE_FRAME_SMOKE_PASS 13/13; synthetic input only; no approved audio or production render requested');
}finally{await rm(dir,{recursive:true,force:true});}
