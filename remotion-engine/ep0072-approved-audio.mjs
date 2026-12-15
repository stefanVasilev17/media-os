// Validate the original approved source; decoding does not create a new take.
export function approvedAudioType(header) {
  const type=String(header??'').split(';',1)[0].trim().toLowerCase();
  if(type!=='audio/wav'&&type!=='audio/mpeg')throw Error('EP0072_APPROVED_TAKE_AUDIO_FORMAT_UNSUPPORTED');
  return type;
}

export function verifyApprovedAudioProbe(probe, type, frames) {
  const duration=frames/30;
  const stream=probe?.streams?.[0];
  const codec=String(stream?.codec_name??'');
  const actualDuration=Number(probe?.format?.duration);
  const supported=type==='audio/wav'
    ?probe?.format?.format_name==='wav'&&codec.startsWith('pcm_')
    :type==='audio/mpeg'&&probe?.format?.format_name==='mp3'&&codec==='mp3';
  if(!Number.isInteger(frames)||frames<600||frames>9000
      ||probe?.streams?.length!==1||stream?.codec_type!=='audio'||!supported
      ||!Number.isFinite(actualDuration)||actualDuration<=0
      ||actualDuration>duration+.002||duration-actualDuration>1/30+.002)
    throw Error('EP0072_APPROVED_CODEC_OR_REAL_DURATION_MISMATCH');
  return actualDuration;
}
