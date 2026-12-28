import {createHash} from 'node:crypto';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import {mkdtemp,writeFile,stat,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {join} from 'node:path';

const exec = promisify(execFile);

export const MAX_REVISION_AUDIO_BYTES = 24 * 1024 * 1024;
const SHA256 = /^[0-9a-f]{64}$/;

export function validateRevisionAudioHash(audioSha256) {
  if (typeof audioSha256 !== 'string' || !SHA256.test(audioSha256)) {
    throw Error('FACTORY_REVISION_AUDIO_SHA256_REQUIRED');
  }
}

export function verifyRevisionVoiceBytes(responseType, audio, audioSha256) {
  validateRevisionAudioHash(audioSha256);
  const type = String(responseType ?? '').split(';', 1)[0].trim().toLowerCase();
  if (!['audio/wav', 'audio/x-wav', 'audio/wave'].includes(type)
      || audio.length < 44 || audio.length > MAX_REVISION_AUDIO_BYTES
      || audio.toString('ascii', 0, 4) !== 'RIFF'
      || audio.toString('ascii', 8, 12) !== 'WAVE') {
    throw Error('FACTORY_REVISION_AUDIO_MUST_BE_PCM_WAV');
  }
  if (createHash('sha256').update(audio).digest('hex') !== audioSha256) {
    throw Error('FACTORY_REVISION_AUDIO_SHA256_MISMATCH');
  }
}

export function verifyRevisionVoiceProbe(probe, durationInFrames) {
  const stream = probe?.streams?.[0];
  const seconds = Number(stream?.duration);
  const videoSeconds = durationInFrames / 30;
  // Accept only uncompressed linear PCM, not WAV-wrapped MP3, ADPCM, µ-law or A-law.
  if (probe?.format?.format_name !== 'wav' || probe?.streams?.length !== 1
      || stream?.codec_type !== 'audio'
      || !/^pcm_(?:[su](?:8|(?:16|24|32)le)|f(?:32|64)le)$/.test(stream.codec_name ?? '')) {
    throw Error('FACTORY_REVISION_AUDIO_MUST_BE_PCM_WAV');
  }
  // The selected voice duration is rounded up to whole frames. Only pad that sub-frame tail.
  if (!Number.isFinite(seconds) || seconds <= 0 || seconds > videoSeconds + 0.002
      || videoSeconds - seconds > 1 / 30 + 0.002) {
    throw Error('FACTORY_REVISION_AUDIO_DURATION_MISMATCH');
  }
}


// Only the already-admitted historical package uses a derived PCM file.
// The queued original SHA binds the selected take; no stored artifact is changed.
export async function decodeLockedRsaVoice(responseType,audio,props,output) {
  const type = String(responseType ?? '').split(';',1)[0].trim().toLowerCase();
  if (props?.packageSceneRevision !== true || props.episodeKey !== 'EP007' || props.shotKey !== 'SHOT06'
      || props.sourceSha256 !== '7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'
      || !['audio/mpeg','audio/mp3'].includes(type)) {
    verifyRevisionVoiceBytes(responseType,audio,props?.audioSha256);
    await writeFile(output,audio,{flag:'wx'});
    return;
  }
  validateRevisionAudioHash(props.audioSha256);
  if (audio.length < 44 || audio.length > MAX_REVISION_AUDIO_BYTES
      || createHash('sha256').update(audio).digest('hex') !== props.audioSha256) {
    throw Error('FACTORY_REVISION_AUDIO_SHA256_MISMATCH');
  }
  const dir=await mkdtemp(join(tmpdir(),'rsa-locked-voice-'));
  const input=join(dir,'approved.mp3');
  try {
    await writeFile(input,audio,{flag:'wx'});
    await exec('ffmpeg',['-v','error','-xerror','-nostdin','-protocol_whitelist','file,pipe',
      '-f','mp3','-i',input,'-map','0:a:0','-vn','-sn','-dn','-c:a','pcm_s16le',
      '-fs',String(MAX_REVISION_AUDIO_BYTES),'-f','wav','-n',output],
      {timeout:20000,maxBuffer:64000});
    if ((await stat(output)).size >= MAX_REVISION_AUDIO_BYTES) throw Error('FACTORY_REVISION_AUDIO_TOO_LARGE');
  } finally { await rm(dir,{recursive:true,force:true}); }
}

/** Decode only the exact admitted imported voice. The original stored object is never changed. */
export async function decodeFirstPassVoice(responseType,audio,props,output){
  if(props?.packageFirstPass!==true||audio.length!==props.voiceBytes)throw Error('PACKAGE_FIRST_PASS_VOICE_BYTES_CHANGED');
  validateRevisionAudioHash(props.audioSha256);
  if(audio.length<44||audio.length>MAX_REVISION_AUDIO_BYTES||createHash('sha256').update(audio).digest('hex')!==props.audioSha256)
    throw Error('PACKAGE_FIRST_PASS_VOICE_SHA_CHANGED');
  const type=String(responseType??'').split(';',1)[0].trim().toLowerCase();
  if(type==='audio/wav'){
    verifyRevisionVoiceBytes(type,audio,props.audioSha256);
    await writeFile(output,audio,{flag:'wx'});
    return;
  }
  if(type!=='audio/mpeg')throw Error('PACKAGE_FIRST_PASS_VOICE_FORMAT_INVALID');
  const dir=await mkdtemp(join(tmpdir(),'package-approved-voice-'));
  const input=join(dir,'approved.mp3');
  try{
    await writeFile(input,audio,{flag:'wx'});
    await exec('ffmpeg',['-v','error','-xerror','-nostdin','-protocol_whitelist','file,pipe',
      '-f','mp3','-i',input,'-map','0:a:0','-vn','-sn','-dn','-c:a','pcm_s16le',
      '-fs',String(MAX_REVISION_AUDIO_BYTES),'-f','wav','-n',output],{timeout:20000,maxBuffer:64000});
    if((await stat(output)).size>=MAX_REVISION_AUDIO_BYTES)throw Error('PACKAGE_FIRST_PASS_DECODED_VOICE_TOO_LARGE');
  }finally{await rm(dir,{recursive:true,force:true});}
}
