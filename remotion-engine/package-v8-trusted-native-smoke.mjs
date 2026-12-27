// Build-only exact trusted bundle exercise; no production assets or paid work.
import {fixture,sha,seal} from './package-v8-render-fixture.mjs';
import {renderReviewedScene} from './reviewed-scene-render.mjs';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
const dir=await mkdtemp(path.join(tmpdir(),'package-v8-trusted-'));
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:8*1024*1024});
try{
 const png=path.join(dir,'synthetic.png');
 ff(['-f','lavfi','-i','color=c=0x203040:s=1920x1080','-frames:v','1','-c:v','png','-threads','1',png]);
 const job=fixture();job.inputProps.previousLastFrameDataUri='data:image/png;base64,'+(await readFile(png)).toString('base64');
 // Synthetic predecessor bytes exercise the visual hold, not historical-byte admission.
 const sample=async(frame,name)=>{
  const output=path.join(dir,name+'.mp4');
  await renderReviewedScene(job,sha,sha,output,{trustedPlanBundle:true,trustedPackageGraph:true,syntheticFrameRange:[frame,frame]});
  const data=ff(['-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1']);
  assert.equal(data.length,1920*1080*3);return data;
 };
 const held=await sample(0,'hold'),base=await sample(155,'base');
 assert.ok(Math.abs(held[0]-32)<8&&Math.abs(held[1]-48)<8&&Math.abs(held[2]-64)<8);
 const g=JSON.parse(job.inputProps.universalGraphJson);g.nodes.find(n=>n.id==='v8-verifier').properties.color='#FF00AA';seal(job.inputProps,'universalGraph',g);
 const edited=await sample(155,'edited');let changed=0;
 for(let y=330;y<530;y++)for(let x=450;x<1470;x++){let i=(y*1920+x)*3;if(Math.abs(base[i]-edited[i])+Math.abs(base[i+1]-edited[i+1])+Math.abs(base[i+2]-edited[i+2])>30)changed++;}
 assert.ok(changed>100,'trusted graph edit must change the intended region');
 console.log('PACKAGE_V8_TRUSTED_BUNDLE_NATIVE_PASS');
}finally{await rm(dir,{recursive:true,force:true})}
