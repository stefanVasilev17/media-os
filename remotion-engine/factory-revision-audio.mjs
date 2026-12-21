import {createHash} from 'node:crypto';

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
