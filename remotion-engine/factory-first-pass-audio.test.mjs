import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {decodeFirstPassVoice,verifyRevisionVoiceProbe} from './factory-revision-audio.mjs';

// Synthetic tones only: no provider calls, private voice, production render or media mutation.
test('first-pass voice bytes and PCM duration remain pinned through native decoding',async()=>{
 const dir=await mkdtemp(join(tmpdir(),'first-pass-audio-test-'));
 try {
  const wav=join(dir,'fixture.wav'),mp3=join(dir,'fixture.mp3');
  execFileSync('ffmpeg',['-v','error','-f','lavfi','-i','sine=frequency=440:sample_rate=44100:duration=5','-c:a','pcm_s16le',wav]);
  execFileSync('ffmpeg',['-v','error','-i',wav,'-c:a','libmp3lame','-b:a','128k',mp3]);
  for(const [index,filename,type] of [[0,wav,'audio/wav'],[1,mp3,'audio/mpeg']]){
   const original=await readFile(filename),sha=createHash('sha256').update(original).digest('hex');
   const props={packageFirstPass:true,voiceBytes:original.length,audioSha256:sha};
   const output=join(dir,'decoded-'+index+'.wav');
   await decodeFirstPassVoice(type,original,props,output);
   const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-show_format','-show_streams','-of','json',output],{encoding:'utf8'}));
   verifyRevisionVoiceProbe(probe,150);
   assert.throws(()=>verifyRevisionVoiceProbe(probe,204),/DURATION_MISMATCH/);
   assert.deepEqual(await readFile(filename),original);
   await assert.rejects(decodeFirstPassVoice(type,original,{...props,voiceBytes:original.length+1},join(dir,'wrong-size.wav')),/VOICE_BYTES_CHANGED/);
   await assert.rejects(decodeFirstPassVoice(type,original,{...props,audioSha256:'0'.repeat(64)},join(dir,'wrong-hash.wav')),/VOICE_SHA_CHANGED/);
   await assert.rejects(decodeFirstPassVoice(type,original,{...props,packageFirstPass:false},join(dir,'wrong-mode.wav')),/VOICE_BYTES_CHANGED/);
   await assert.rejects(decodeFirstPassVoice('application/octet-stream',original,props,join(dir,'wrong-type.wav')),/VOICE_FORMAT_INVALID/);
  }
 } finally {await rm(dir,{recursive:true,force:true});}
});
