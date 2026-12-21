export function ep007Shot03FrameArgs(source,frame,output){
  if(typeof source!=='string'||!source||typeof output!=='string'||!output||!Number.isSafeInteger(frame)||frame<0)
    throw Error('EP007_SHOT03_INVALID_FRAME_EXTRACTION_INPUT');
  return ['-hide_banner','-loglevel','error','-xerror','-nostdin',
    '-i',source,'-map','0:v:0','-an','-vf','select=eq(n\\,'+frame+')',
    '-fps_mode:v','passthrough','-frames:v','1','-update','1','-y',output];
}
