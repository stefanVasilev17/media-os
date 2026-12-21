import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {inflateSync} from 'node:zlib';
// Read the actual Chromium PNG pixels, not just file existence. No extra dependency.
function backgroundSamples(png){
 const w=png.readUInt32BE(16),h=png.readUInt32BE(20),depth=png[24],type=png[25];
 assert.ok(depth===8&&(type===2||type===6)&&png[28]===0,'expected non-interlaced RGB/RGBA still');
 const bpp=type===6?4:3,stride=w*bpp,parts=[];
 for(let off=8;off+12<=png.length;){const n=png.readUInt32BE(off),tag=png.toString('ascii',off+4,off+8);if(tag==='IDAT')parts.push(png.subarray(off+8,off+8+n));off+=12+n;if(tag==='IEND')break;}
 const bytes=inflateSync(Buffer.concat(parts));assert.equal(bytes.length,h*(stride+1));
 const points=[[24,24],[w-25,24],[24,h-25],[w-25,h-25],[24,Math.floor(h/2)],[w-25,Math.floor(h/2)]];
 let prev=Buffer.alloc(stride),row=Buffer.alloc(stride);const samples=[];let privateKeyGreen=0,explanationGreen=0;
 const paeth=(a,b,c)=>{const p=a+b-c,pa=Math.abs(p-a),pb=Math.abs(p-b),pc=Math.abs(p-c);return pa<=pb&&pa<=pc?a:pb<=pc?b:c;};
 for(let y=0;y<h;y++){
  const offset=y*(stride+1),filter=bytes[offset];assert.ok(filter<=4);
  for(let i=0;i<stride;i++){const a=i>=bpp?row[i-bpp]:0,b=prev[i],c=i>=bpp?prev[i-bpp]:0;row[i]=(bytes[offset+1+i]+(filter===0?0:filter===1?a:filter===2?b:filter===3?Math.floor((a+b)/2):paeth(a,b,c)))&255;}
  for(const [x,sy] of points)if(y===sy)samples.push(Array.from(row.subarray(x*bpp,x*bpp+3)));
  // Target the actual RSA Private key glyph and green concluding sentence, not the terminal.
  if((y>=500&&y<=625)||(y>=780&&y<=830)){
   const [lo,hi]=y<=625?[1540,1700]:[470,1450];
   for(let x=lo;x<=hi;x++){
    const i=x*bpp;
    if(Math.abs(row[i]-70)<=12&&Math.abs(row[i+1]-219)<=12&&Math.abs(row[i+2]-162)<=12){
     if(y<=625)privateKeyGreen++;else explanationGreen++;
    }
   }
  }
  [prev,row]=[row,prev];
 }
 return {samples,privateKeyGreen,explanationGreen};
}

// Build-only synthetic stills: no approved audio, production requests or movie rendering.
const dir=await mkdtemp(path.join(tmpdir(),'ep0072-v10-'));
const inputProps={episodeKey:'EP0072',shotKey:'SHOT01',packageId:'9dac04aa-6177-4a24-8f82-3b76d9242c68',durationInFrames:929,sourceSha256:'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b',narrationSha256:'1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029',visualSha256:'358213ec1fa422e5481456a3c964ee853225492945dacf24c62ac6de70e4886f',expectedSourceCommit:'a'.repeat(40),audioSha256:'b'.repeat(64),voiceTakeId:'9e9acdd9-7250-4bfe-85b9-7dbd880de694',previewOnly:false,directorCpuApproved:true,cueFrames:Object.fromEntries([12,94,210,345,480,620,740,850].map((f,i)=>['SHOT01-B0'+(i+1),f]))};
const serveUrl=path.resolve('build'),browserExecutable='/app/chromium-software-webgl.sh';
try{
 const composition=await selectComposition({serveUrl,id:'EP0072-SHOT01-P2-V4-VISUAL',inputProps,browserExecutable,timeoutInMilliseconds:120000,logLevel:'warn'});
 assert.equal(composition.durationInFrames,929);assert.equal(composition.width,1920);assert.equal(composition.height,1080);assert.equal(composition.fps,30);
 // Synthetic B05=480, visual transition=540, B06=620; the production cues are not replaced.
 const frames=[65,66,67,150,170,290,358,382,396,422,430,470,480,500,530,539,540,550,564,575,610,620,755,862,874,887,902,919,928];
 for(const frame of frames){
  const output=path.join(dir,frame+'.png');
  await renderStill({composition,serveUrl,inputProps,browserExecutable,frame,output,imageFormat:'png',timeoutInMilliseconds:120000,logLevel:'warn'});
  const data=await readFile(output);assert.equal(data.readUInt32BE(16),1920);assert.equal(data.readUInt32BE(20),1080);
  assert.ok(data.length>10000,'unexpected tiny PNG');
  const {samples,privateKeyGreen,explanationGreen}=backgroundSamples(data);assert.equal(samples.length,6);
  assert.ok(samples.every(rgb=>rgb.every(v=>v<=22)&&Math.max(...rgb)-Math.min(...rgb)<=12),'near-black perimeter regression at frame '+frame+': '+JSON.stringify(samples));
  if([480,500,530,539,540].includes(frame)){
   assert.ok(privateKeyGreen>200,'green private key not fully visible at '+frame+': '+privateKeyGreen);
   assert.ok(explanationGreen>200,'green explanation not fully visible at '+frame+': '+explanationGreen);
  }
  if(frame===564)assert.ok(privateKeyGreen<100,'RSA key still visible after terminal crossfade');
  console.log('EP0072_V10_NATIVE_STILL_PASS frame='+frame+' 1920x1080 bytes='+data.length+' keyGreen='+privateKeyGreen+' explanationGreen='+explanationGreen+' background='+JSON.stringify(samples));
 }
 console.log('EP0072_V10_NATIVE_STILL_PASS '+frames.length+'/'+frames.length+' synthetic input only; completed private key and explanation pixel gates passed');
}finally{await rm(dir,{recursive:true,force:true});}
