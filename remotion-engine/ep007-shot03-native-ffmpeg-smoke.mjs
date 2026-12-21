import {execFileSync} from 'node:child_process';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {ep007Shot03FrameArgs} from './ep007-shot03-frame-extraction.mjs';
const dir=await mkdtemp(path.join(tmpdir(),'ep007-shot03-ffmpeg-'));
const ffmpeg=args=>execFileSync('ffmpeg',args,{encoding:'utf8',timeout:60000,maxBuffer:4*1024*1024});
const hashes=text=>text.split('\n').filter(line=>line&&!line.startsWith('#')).map(line=>line.split(',').at(-1).trim());
try{
 const video=path.join(dir,'source.mp4');
 ffmpeg(['-hide_banner','-loglevel','error','-nostdin','-f','lavfi','-i','testsrc2=size=320x180:rate=30','-frames:v','60','-c:v','libx264','-pix_fmt','yuv420p','-y',video]);
 const expected=hashes(ffmpeg(['-hide_banner','-loglevel','error','-i',video,'-map','0:v:0','-an','-vf','format=rgb24','-fps_mode:v','passthrough','-f','framemd5','-']));
 assert.equal(expected.length,60);
 assert.notEqual(expected[0],expected[59]);
 for(const index of [0,59]){
   const png=path.join(dir,'frame-'+index+'.png');
   ffmpeg(ep007Shot03FrameArgs(video,index,png));
   const bytes=await readFile(png);
   assert.equal(bytes.readUInt32BE(16),320);assert.equal(bytes.readUInt32BE(20),180);
   const actual=hashes(ffmpeg(['-hide_banner','-loglevel','error','-i',png,'-map','0:v:0','-an','-vf','format=rgb24','-f','framemd5','-']));
   assert.deepEqual(actual,[expected[index]]);
 }
 console.log('EP007_SHOT03_NATIVE_FFMPEG_EXACT_FIRST_AND_LAST_FRAME_PASS');
}finally{await rm(dir,{recursive:true,force:true});}
