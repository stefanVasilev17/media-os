import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {execFileSync} from 'node:child_process';
import {createHash,randomUUID} from 'node:crypto';
import {bundle} from '@remotion/bundler';
import {selectComposition,renderMedia,ensureBrowser} from '@remotion/renderer';
import {prepareScenePlanVoice,muxScenePlanVoice,scenePlanCompletionHeader,SCENE_PLAN_COMPOSITION} from './scene-plan-execution.mjs';
if(process.env.MEDIAOS_EXEC007_SYNTHETIC!=='build-local-only'||process.env.BASE_COMMIT!=='1733e0606004003a5ba365fc8dcb3dc8bc7a5658')throw Error('EXEC007_EXPLICIT_SYNTHETIC_GATE_REQUIRED');
const hash=b=>createHash('sha256').update(b).digest('hex');
const check=(c,m)=>{if(!c)throw Error(m)};
for (const n of ['remotion','@remotion/bundler','@remotion/renderer']) {
  const p=JSON.parse(await fs.readFile(`node_modules/${n}/package.json`,'utf8'));
  check(p.version==='4.0.532','REMOTION_VERSION_DRIFT '+n);
}
console.log('EXEC006_NATIVE_REMOTION_VERSION=4.0.532');
const fixture=JSON.parse(await fs.readFile('test/scene-plan-preview/continued-production-wire-fixture.json','utf8'));
check(fixture.scope==='OFFLINE_SYNTHETIC_PRODUCTION_WIRE_TEST','SYNTHETIC_ONLY');
const props=fixture.shots[0], frames=JSON.parse(props.scenePlanJson).durationInFrames;
check(props.episodeKey==='EP008'&&props.shotKey==='SHOT01'&&props.scope==='ADMITTED_SCENE_PLAN_V1'&&frames===90,'EXACT_SYNTHETIC_SHOT');
const scratch=await fs.mkdtemp(path.join(os.tmpdir(),'exec006-native-'));
let prepared;
try {
  // A generated test tone only: not a real ElevenLabs take or Director approval.
  const wav=path.join(scratch,'synthetic-tone.wav');
  execFileSync('ffmpeg',['-v','error','-f','lavfi','-i','sine=frequency=440:sample_rate=48000:duration=3','-c:a','pcm_s16le',wav]);
  const audio=await fs.readFile(wav), commit=process.env.BASE_COMMIT;
  const job={compositionId:SCENE_PLAN_COMPOSITION,profile:'REVIEW',width:1920,height:1080,fps:30,episodeId:null,renderId:randomUUID(),durationInFrames:frames,inputProps:{...props,durationInFrames:frames,maximumFrames:frames,expectedSourceCommit:commit,referenceCommit:'24f537d7eab6f819261edb649c41a93d2ce7c844',packageId:randomUUID(),renderRequestId:randomUUID(),auditId:randomUUID(),voiceTakeId:randomUUID(),directorCpuApproved:true,prototypeBytesVerified:true,previewOnly:false,scriptRevision:1,audioBytes:audio.length,measuredSeconds:'3.000',sourceSha256:hash('synthetic source'),previewSha256:hash('synthetic preview'),scenePlanSha256:hash(props.scenePlanJson),catalogSha256:hash('synthetic catalog'),referenceDependencySha256:hash('synthetic reference'),narrationSha256:hash('synthetic narration'),audioSha256:hash(audio),alignmentMetadataSha256:hash('synthetic alignment'),selectedPrototypeSha256:hash('synthetic p3'),candidatePrototypeSha256s:[hash('synthetic p1'),hash('synthetic p2'),hash('synthetic p3')]}};
  const fetchVoice=async()=>new Response(audio,{headers:{'content-length':String(audio.length)}});
  prepared=await prepareScenePlanVoice(job,commit,SCENE_PLAN_COMPOSITION,fetchVoice);
  const browser=await ensureBrowser();
  console.log('EXEC006_NATIVE_BROWSER_READY='+JSON.stringify(browser));
  const serveUrl=await bundle({entryPoint:path.resolve('src/factory/index.ts'),outDir:path.join(scratch,'bundle')});
  const inputProps=job.inputProps;
  const composition=await selectComposition({serveUrl,id:SCENE_PLAN_COMPOSITION,inputProps,timeoutInMilliseconds:120000,logLevel:'warn'});
  check(composition.width===1920&&composition.height===1080&&composition.fps===30&&composition.durationInFrames===frames,'COMPOSITION_CLOCK');
  const videoPath=path.join(scratch,'synthetic.mp4');
  await renderMedia({serveUrl,composition,inputProps,codec:'h264',outputLocation:videoPath,imageFormat:'jpeg',jpegQuality:90,crf:18,x264Preset:'veryfast',hardwareAcceleration:'disable',concurrency:2,disallowParallelEncoding:true,timeoutInMilliseconds:120000,logLevel:'warn'});
  const evidence=await muxScenePlanVoice(job,videoPath,prepared,fetchVoice);
  const bytes=await fs.readFile(videoPath);
  check(scenePlanCompletionHeader(evidence,bytes).length>0,'NATIVE_RECEIPT');
  execFileSync('ffmpeg',['-v','error','-xerror','-i',videoPath,'-f','null','-']);
  console.log('EXEC006_NATIVE_PASS='+JSON.stringify({...evidence,scope:'SYNTHETIC_NATIVE_RENDER_AND_MUX_ONLY',productionAttestation:false,strictPcmAcceptance:false}));
} finally {
  if(prepared)await fs.rm(prepared.scratch,{recursive:true,force:true});
  await fs.rm(scratch,{recursive:true,force:true});
}
