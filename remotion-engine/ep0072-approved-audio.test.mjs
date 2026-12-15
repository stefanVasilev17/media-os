import test from 'node:test';
import assert from 'node:assert/strict';
import {approvedAudioType,verifyApprovedAudioProbe} from './ep0072-approved-audio.mjs';
const probe=(codec,format,duration='30.950')=>({streams:[{codec_type:'audio',codec_name:codec}],format:{format_name:format,duration}});
test('approved MP3 and PCM WAV retain the measured 929-frame source duration',()=>{
  assert.equal(verifyApprovedAudioProbe(probe('mp3','mp3'),approvedAudioType('audio/mpeg'),929),30.95);
  assert.equal(verifyApprovedAudioProbe(probe('pcm_s16le','wav'),approvedAudioType('audio/wav'),929),30.95);
});
test('reject unsupported MIME and codec mismatch',()=>{
  assert.throws(()=>approvedAudioType('audio/ogg'));
  assert.throws(()=>verifyApprovedAudioProbe(probe('aac','wav'),'audio/wav',929));
  assert.throws(()=>verifyApprovedAudioProbe(probe('mp3','mp3'),'audio/wav',929));
  assert.throws(()=>verifyApprovedAudioProbe(probe('pcm_s16le','wav'),'audio/mpeg',929));
});
test('reject missing, short, long, nonfinite or multiple audio streams',()=>{
  for(const d of ['30','31.1','NaN','0'])assert.throws(()=>verifyApprovedAudioProbe(probe('mp3','mp3',d),'audio/mpeg',929));
  assert.throws(()=>verifyApprovedAudioProbe({},'audio/mpeg',929));
  const p=probe('mp3','mp3');p.streams.push(p.streams[0]);
  assert.throws(()=>verifyApprovedAudioProbe(p,'audio/mpeg',929));
});
