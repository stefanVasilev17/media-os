// Build-only exact pixel comparison; no production queue, credentials, audio or storage.
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
const dir=await mkdtemp(path.join(tmpdir(),'universal-ep003-parity-'));
const serveUrl=path.resolve('build-universal-scene-candidate');
const browserExecutable='/app/chromium-software-webgl.sh';
const id='Universal-EP003-Database-Parity-V1';
const rgb=file=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-i',file,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1'],{timeout:30000,maxBuffer:8*1024*1024});
try{
 for(const frame of [0,31,79]){
  const images=[];
  for(const reference of [true,false]){
   const inputProps={reference};
   const composition=await selectComposition({serveUrl,id,inputProps,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
   assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
   const output=path.join(dir,reference?'original.png':'adapter.png');
   await renderStill({composition,serveUrl,inputProps,browserExecutable,frame,output,imageFormat:'png',overwrite:true,timeoutInMilliseconds:120000,logLevel:'warn'});
   images.push(rgb(output));
  }
  assert.equal(images[0].length,1920*1080*3);assert.equal(images[1].length,images[0].length);
  // A transparent/blank match is not acceptance.
  const i=(540*1920+960)*3,background=images[0].subarray(0,3);
  assert.notDeepEqual(images[0].subarray(i,i+3),background);
  let max=0,changed=0,total=0;
  for(let i=0;i<images[0].length;i++){const diff=Math.abs(images[0][i]-images[1][i]);max=Math.max(max,diff);changed+=diff>2?1:0;total+=diff;}
  // Exact same source subtree, local phase and geometry. Permit minor raster rounding only.
  assert.ok(max<=8&&changed<=1000&&total/images[0].length<=.005,
    'EP003_DATABASE_PARITY_FAILED '+JSON.stringify({frame,max,changed,mean:total/images[0].length}));
  console.log('UNIVERSAL_EP003_DATABASE_PARITY_PASS '+JSON.stringify({frame,max,changed,mean:total/images[0].length}));
 }
}finally{await rm(dir,{recursive:true,force:true});}
