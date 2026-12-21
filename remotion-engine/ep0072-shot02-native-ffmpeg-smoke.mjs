import {execFileSync} from 'node:child_process';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {ep007Shot03FrameArgs} from './ep007-shot03-frame-extraction.mjs';
const worker=await readFile(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
const start=worker.indexOf('async function preflightEp0072Shot02PreviousVideo(');
const end=worker.indexOf('async function preflightEp007Shot03PreviousVideo(',start);
assert.ok(start>=0&&end>start);
const section=worker.slice(start,end);
assert.ok(section.includes("await runProcess('ffmpeg',ep007Shot03FrameArgs(source,928,last));"));
assert.ok(section.includes("await runProcess('ffmpeg',ep007Shot03FrameArgs(outputPath,0,first));"));
assert.ok(!section.includes("'-vsync'"));
assert.ok(section.includes("Number(stream.nb_read_frames)!==929"));
assert.ok(section.includes("sha!==inputProps.previousVideoSha256"));
assert.ok(section.includes("psnr<34"));
assert.ok(section.includes("new Set(hashes).size<5"));
const dir=await mkdtemp(path.join(tmpdir(),'ep0072-shot02-exact-frame-'));
const ffmpeg=args=>execFileSync('ffmpeg',args,{encoding:'utf8',timeout:120000,maxBuffer:4*1024*1024});
const hashes=text=>text.split('\n').filter(line=>line&&!line.startsWith('#')).map(line=>line.split(',').at(-1).trim());
try{
 const video=path.join(dir,'source.mp4');
 ffmpeg(['-hide_banner','-loglevel','error','-nostdin','-f','lavfi','-i','testsrc2=size=320x180:rate=30','-frames:v','929','-c:v','libx264','-pix_fmt','yuv420p','-y',video]);
 const expected=hashes(ffmpeg(['-hide_banner','-loglevel','error','-i',video,'-map','0:v:0','-an','-vf','format=rgb24','-fps_mode:v','passthrough','-f','framemd5','-']));
 assert.equal(expected.length,929);
 assert.notEqual(expected[0],expected[928]);
 for(const index of [0,928]){
   const png=path.join(dir,'frame-'+index+'.png');
   const args=ep007Shot03FrameArgs(video,index,png);
   assert.ok(args.includes('-fps_mode:v')&&args.includes('passthrough')&&!args.includes('-vsync'));
   ffmpeg(args);
   const bytes=await readFile(png);
   assert.equal(bytes.readUInt32BE(16),320);assert.equal(bytes.readUInt32BE(20),180);
   const actual=hashes(ffmpeg(['-hide_banner','-loglevel','error','-i',png,'-map','0:v:0','-an','-vf','format=rgb24','-f','framemd5','-']));
   assert.deepEqual(actual,[expected[index]]);
   console.log('EP0072_SHOT02_NATIVE_FFMPEG_EXACT_FRAME_PASS frame='+index+' synthetic 929-frame MP4');
 }
 console.log('EP0072_SHOT02_NATIVE_FFMPEG_COMPATIBILITY_PASS 2/2');
}finally{await rm(dir,{recursive:true,force:true});}
