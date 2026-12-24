// Build-only exercise of the standard reviewed-scene render process.
// Synthetic props, no production queue, credentials, voice or video storage.
import {renderReviewedScene} from './reviewed-scene-render.mjs';
import {syntheticHighFidelityArchitecturePlan} from './scene-plan-schema.mjs';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {COMPOSITION,PACKAGE,SOURCE,NARRATION,VISUAL_CONTRACT,PREVIOUS_RENDER,PREVIOUS_COMMIT,PREVIOUS_VIDEO_SHA,PREVIOUS_FRAMES,IDS,LEAD} from './src/episodes/ep0072/shot04Timing.ts';
const dir=await mkdtemp(path.join(tmpdir(),'reviewed-smoke-'));
const ff=args=>execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-nostdin',...args],{timeout:120000,maxBuffer:8*1024*1024});
const sha='a'.repeat(40),id='00000000-0000-4000-8000-000000000001';
try{
 const predecessor=path.join(dir,'synthetic-only.png'),output=path.join(dir,'synthetic.mp4');
 ff(['-f','lavfi','-i','color=c=0x203040:s=1920x1080','-frames:v','1','-c:v','png','-threads','1',predecessor]);
 const previous=await readFile(predecessor);
 const props={episodeKey:'EP0072',shotKey:'SHOT04',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:VISUAL_CONTRACT,
  renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:id,sourceRevisionId:id,reviewedReleaseId:id,scenePlan:syntheticHighFidelityArchitecturePlan(),expectedSourceCommit:sha,audioSha256:'b'.repeat(64),
  durationInFrames:1800,audioOffsetFrames:LEAD,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,[165,320,650,1020,1280,1620][i]])),
  previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:createHash('sha256').update(previous).digest('hex'),
  previousFrameCount:PREVIOUS_FRAMES,previousLastEncodedFrame:PREVIOUS_FRAMES-1,previousLastFrameDataUri:'data:image/png;base64,'+previous.toString('base64')};
 for(const frame of [345,735,1080,1365]){
 let lastProgress=5;
 await renderReviewedScene({compositionId:COMPOSITION,renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:1800,inputProps:props},
  sha,sha,output,{trustedPlanBundle:true,syntheticFrameRange:[frame,frame],onProgress:n=>{lastProgress=n;}});
 assert.equal(lastProgress,89,'trusted native frame progress must reach parent');
 const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_name,width,height,nb_read_frames','-of','json',output],{encoding:'utf8',timeout:20000})).streams[0];
 assert.equal(probe.codec_name,'h264');assert.equal(probe.width,1920);assert.equal(probe.height,1080);assert.equal(Number(probe.nb_read_frames),1);
 await rm(output);console.log('DECLARATIVE_SCENE_NATIVE_FRAME_PASS frames=1 codec=h264 phaseFrame='+frame+' planVersion=4');
 }
}finally{await rm(dir,{recursive:true,force:true});}
