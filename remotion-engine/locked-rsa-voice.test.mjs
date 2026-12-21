import {strict as assert} from 'node:assert';
import {createHash} from 'node:crypto';
import {test} from 'node:test';
import {verifyRevisionVoiceProbe,decodeLockedRsaVoice} from './factory-revision-audio.mjs';

test('only exact historical RSA package decodes pinned original MP3, native strict PCM is unchanged',async()=>{
  const {execFileSync}=await import('node:child_process');
  const {mkdtemp,readFile,rm}=await import('node:fs/promises');
  const {join}=await import('node:path');
  const {tmpdir}=await import('node:os');
  const dir=await mkdtemp(join(tmpdir(),'rsa-voice-test-'));
  try {
    const original=join(dir,'original.mp3'),output=join(dir,'decoded.wav');
    execFileSync('ffmpeg',['-v','error','-f','lavfi','-i','sine=frequency=440:sample_rate=44100:duration=1','-c:a','libmp3lame',original]);
    const audio=await readFile(original),audioSha256=createHash('sha256').update(audio).digest('hex');
    const rsa={episodeKey:'EP007',shotKey:'SHOT06',packageSceneRevision:true,
      sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104',audioSha256};
    await decodeLockedRsaVoice('audio/mpeg',audio,rsa,output);
    const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-show_streams','-show_format','-of','json',output]));
    verifyRevisionVoiceProbe(probe,30);
    assert.deepEqual(await readFile(original),audio);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,audioSha256:'0'.repeat(64)},join(dir,'wrong.wav')),/SHA256_MISMATCH/);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,shotKey:'SHOT05'},join(dir,'other.wav')),/MUST_BE_PCM_WAV/);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,episodeKey:'EP009'},join(dir,'native.wav')),/MUST_BE_PCM_WAV/);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,sourceSha256:'0'.repeat(64)},join(dir,'source.wav')),/MUST_BE_PCM_WAV/);
  } finally {await rm(dir,{recursive:true,force:true});}
});
