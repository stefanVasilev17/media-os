import {describe,it,expect} from 'vitest';
import {readFileSync} from 'node:fs';
const page=readFileSync(new URL('./DirectorQuietEpisodePage.tsx',import.meta.url),'utf8');
const app=readFileSync(new URL('../App.tsx',import.meta.url),'utf8');
describe('MediaOS minimal Director surface is built from exact native operations',()=>{
  it('uses one mutually exclusive Director Chat and resets render consent on revision changes',()=>{
    expect(page.match(/<DirectorShotChat\b/g)).toHaveLength(1);
    expect(page).toMatch(/<DirectorShotChat[^>]*shotKey=\{activeShot\}/);
    expect(page).toContain("activeShot==='SHOT04'");
    expect(page).toContain("(sourceRevisionId??'original')");
    expect(page).toContain('sourceRevisionId={sourceRevisionId}');
  });
  it('preserves episode selector and sends imported packages to one quiet screen',()=>{
    expect(app).toContain('EpisodeSelectorPage');
    expect(app).toContain('DirectorQuietEpisodePage');
    expect(app).toContain("hash === '#/'");
  });
  it('shows only a script editor, ElevenLabs, render and full film without factory panels',()=>{
    expect(page).toContain('Your narration');
    expect(page).toContain('Generate voice');
    expect(page).toContain('Render video');
    expect(page).toContain('Lock SHOT & add to Full Video');
    expect(page).toContain('Full Video');
    expect(page).not.toContain('EpisodeAiAuthorizationPanel');
    expect(page).not.toContain('EpisodeCodexCloudPanel');
    expect(page).not.toContain('EpisodeFactoryProductionPanel');
  });
  it('requires explicit approval for both paid voice and bounded CPU render',()=>{
    expect(page).toContain('confirmPaidElevenLabs:true');
    expect(page).toContain('confirmCpuRender:true');
    expect(page).toContain('confirmLock:true');
    expect(page).toContain('expectedSourceCommit:readiness.expectedSourceCommit');
    expect(page).toContain('voiceConsent');
    expect(page).toContain('cpuConsent');
  });
  it('uses reviewed MP4 IDs to lock, and one unified player for contiguous film',()=>{
    expect(page).toContain("film/locks/");
    expect(page).toContain('renderId,confirmLock:true');
    expect(page).toContain('lockShot(selectedVideo.renderId)');
    expect(page).toContain('key={fullUrl}');
    expect(page).toContain('src={fullUrl}');
    expect(page).toContain('episode.shots.map');
  });
});

describe('Long episode Full Video remains one player and non-blocking',()=>{
  it('keeps checking for one full master when consecutive locked clips exist',()=>{
    expect(page).toContain("film?.state==='READY'");
    expect(page).toContain("film?.state==='ASSEMBLY_FAILED'");
    expect(page).toContain('(film?.locks.length??0)<2');
    expect(page).toContain('window.setInterval');
    expect(page).toContain('window.clearInterval');
    expect(page).toContain('The combined MP4 will appear automatically in this single player.');
    expect(page).toContain('Full Video is ready.');
    expect(page).toContain('src={fullUrl}');
    expect(page).toContain('key={fullUrl}');
  });
  it('offers retry only after failure, never a new paid Remotion job',()=>{
    expect(page).toContain("film?.state==='ASSEMBLY_FAILED'");
    expect(page).toContain("root+'/film/retry'");
    expect(page).toContain('confirmRetry:true');
    expect(page).toContain('Locked SHOT MP4s are preserved.');
    expect(page).toContain('no new Remotion or ElevenLabs call');
  });
});

describe('Director sees only one current SHOT preview and one Full Video tab',()=>{
  it('never shows a visible render-version history or older video label',()=>{
    expect(page).toContain('const selectedVideo=locked');
    expect(page).toContain('savedRenders.find(item=>item.renderId===locked.renderId)');
    expect(page).toContain('savedRenders.find(item=>item.canLock)');
    expect(page).toContain('src={shotVideoUrl}');
    expect(page).not.toContain('savedRenders.map(');
    expect(page).not.toContain('Earlier completed video');
    expect(page).not.toContain('Earlier source versions');
    expect(page).not.toContain('Saved version ');
    expect(page).not.toContain('Existing videos & Lock');
  });
  it('Full Video shows only latest Director-locked SHOTs and one assembled film player',()=>{
    expect(page).toContain('> Full Video</button>');
    expect(page).toContain('src={fullUrl}');
    expect(page).toContain('key={fullUrl}');
    expect(page).not.toContain('lockedClipsToPreview=(film?.locks??[]).filter');
    expect(page).not.toContain('!(film?.renderIds??[]).includes(item.renderId)');
    expect(page).not.toContain('lockedClipsToPreview.map(item=>');
    expect(page).not.toContain('src={lockedVideoUrl(item.renderId)}');
    expect(page).toContain('Locked');
    expect(page).toContain('Only the combined MP4 of the currently locked sequence is shown.');
  });
  it('does not auto lock or start any new paid render from the Full Video tab',()=>{
    expect(page).toContain('lockShot(selectedVideo.renderId)');
    expect(page).toContain('confirmLock:true');
    expect(page).toContain('Render new video (optional)');
    expect(page).toContain('open={!checkingSaved&&!shotVideoUrl}');
    expect(page).toContain('confirmCpuRender:true');
    expect(page).toContain('I approve one new video render using Railway CPU.');
    expect(page).toContain('This video cannot be locked because its original voice approval');
  });
});

describe('Full Video browser compatibility fallback',()=>{
  it('exposes playback errors and plays exact ordered Director-locked renders',()=>{
    expect(page).toContain('film?.renderIds??[]');
    expect(page).toContain('lock.renderId===id');
    expect(page).toContain('fallbackClips.every(Boolean)');
    expect(page).toContain('src={lockedVideoUrl(fallbackClip.renderId)}');
    expect(page).toContain('onEnded={()=>setFallbackIndex');
    expect(page).toContain('Play original SHOTs in sequence');
    expect(page).toContain('event.currentTarget.error?.code');
    expect(page).toContain('Return to Full Video');
  });
});


describe('New episode voice intake is independent of EP004 film support',()=>{
  it('does not couple successful voice loading to an optional film request',()=>{
    expect(page).not.toContain('Promise.all([');
    expect(page).toContain('.then(result<Voice>).then(v=>');
    expect(page).toContain('setVoice(v);setScript(v.narration);setDirection(v.voiceDirection)');
    expect(page).toContain('if(active)setFilmError(errorText(e))');
  });
  it('does not use EP004 film endpoints or render compositions for unconfigured episodes',()=>{
    expect(page).toContain("if(episode?.episodeKey!=='EP004'&&episode?.episodeKey!=='EP005'&&episode?.episodeKey!=='EP0072'){setFilm(null);return;}");
    expect(page).toContain("if(episode?.episodeKey!=='EP003'&&episode?.episodeKey!=='EP004'&&episode?.episodeKey!=='EP005'&&episode?.episodeKey!=='EP0072')return;");
    expect(page).toContain("const target=episode?.episodeKey==='EP004'?compositions[activeShot]:premiumShot?(activeShot==='SHOT12'?'EP005-SHOT12-REUSE-FINALE-V1-VISUAL':activeShot==='SHOT11'?'EP005-SHOT11-DELIVERY-COST-V1-VISUAL':activeShot==='SHOT10'?'EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL':activeShot==='SHOT09'?'EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL':activeShot==='SHOT08'?'EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL':activeShot==='SHOT07'?'EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL':activeShot==='SHOT06'?'EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL':activeShot==='SHOT05'?'EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL':activeShot==='SHOT04'?'EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL':activeShot==='SHOT03'?'EP005-SHOT03-COLD-CACHE-V1-VISUAL':activeShot==='SHOT02'?'EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL':'EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'):undefined;");
    expect(page).toContain('Full Video production is not configured for this episode yet.');
  });
});

 it('EP005 finale seals the exact predecessor chain with explicit confirmation',()=>{
    expect(page).toContain('Lock all 12 SHOTs & assemble Full Video');
    expect(page).toContain('LOCK the reviewed SHOT12 and its exact 11 predecessor MP4s');
    expect(page).toContain('renderId,confirmLock:true');
 });

describe('Full Video publishing downloads',()=>{
  it('exports only the current complete locked master and exposes three download actions',()=>{
    expect(page).toContain('film.shotCount===episode.shots.length');
    expect(page).toContain("encodeURIComponent(film?.filmId??'')");
    expect(page).toContain("exportUrl('download')");
    expect(page).toContain("exportText('subtitles')");
    expect(page).toContain("exportText('transcript')");
  });
});

const ep006Panel=readFileSync(new URL('../components/Ep006Shot01RenderPanel.tsx',import.meta.url),'utf8');
describe('EP006 exact SHOT01 is reachable in the normal quiet Director Video section',()=>{
 it('mounts the dedicated owner-scoped panel instead of the unconfigured fallback only for EP006 SHOT01',()=>{
  expect(page).toContain("const ep006Shot01=episode?.episodeKey==='EP006'&&activeShot==='SHOT01';");
  expect(page).toContain(':ep006Shot01?<Ep006Shot01RenderPanel');
  expect(page).toContain('directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:!target?');
 });
 it('uses the dedicated readiness/status endpoints and current selected voice with audited explicit CPU consent',()=>{
  expect(ep006Panel).toContain("base+'/ep006-render-readiness'");
  expect(ep006Panel).toContain("base+'/ep006-render-status'");
  expect(ep006Panel).toContain("directorMutation(base+'/ep006-render'");
  expect(ep006Panel).toContain('directorVoice.selectedTakeId===ready?.selectedTakeId');
  expect(ep006Panel).toContain('directorVoice.narrationSha256===ready?.narrationSha256');
  expect(ep006Panel).toContain('confirmCpuRender:true');
  expect(ep006Panel).toContain('!eligible||!ready||!consent||inFlight.current||occupied');
  expect(ep006Panel).toContain('setChecking(true);setReady(null);setConsent(false)');
  expect(ep006Panel).toContain("job?.status==='READY'");
  expect(ep006Panel).toContain('controls playsInline');
  expect(ep006Panel).not.toContain('/film/locks/');
 });
});

const ep0072Panel=readFileSync(new URL('../components/Ep0072Shot01RenderPanel.tsx',import.meta.url),'utf8');
describe('EP0072 approved V10 historical asset lock integration',()=>{
 it('loads the owner-scoped exact saved candidate independently of current application SHA',()=>{
  expect(ep0072Panel).toContain('f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4');
  expect(ep0072Panel).toContain('8c17ae141f970610c1299475aab00ca82458b91e');
  expect(ep0072Panel).toContain("base+'/candidates/SHOT01'");
  expect(ep0072Panel).toContain('exact.sourceCommit!==APPROVED_COMMIT');
  expect(ep0072Panel).toContain('exact.renderId!==APPROVED_RENDER');
  expect(ep0072Panel).toContain('exact.durationInFrames!==929');
  expect(ep0072Panel).not.toContain("base+'/ep0072-render'");
 });
 it('requires explicit audited confirmation, exact receipt and no automatic write retry',()=>{
  expect(ep0072Panel).toContain('Lock SHOT & add to Full Video');
  expect(ep0072Panel).toContain('window.confirm');
  expect(ep0072Panel).toContain("directorMutation(base+'/locks/SHOT01'");
  expect(ep0072Panel).toContain('renderId:APPROVED_RENDER,confirmLock:true');
  expect(ep0072Panel).toContain('film.locks[0].renderId!==APPROVED_RENDER');
  expect(ep0072Panel).toContain('locked:true,canLock:false');
  expect(ep0072Panel).toContain('inFlight.current');
  expect(ep0072Panel).toContain('Refresh the saved status before any retry');
  expect(ep0072Panel).not.toContain('confirmCpuRender:true');
 });
 it('updates the shared Full Video and locked shot count while keeping export disabled',()=>{
  expect(page).toContain("episode?.episodeKey!=='EP005'&&episode?.episodeKey!=='EP0072'");
  expect(page).toContain('onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))}');
  expect(page).toContain("episode.episodeKey!=='EP0072'&&film.shotCount===episode.shots.length");
 });
});

const ep0072Shot02Panel=readFileSync(new URL('../components/Ep0072Shot02RenderPanel.tsx',import.meta.url),'utf8');
describe('EP0072 SHOT02 immutable V3 approval integration',()=>{
 it('exposes an exact historical SHOT02 lock, never a new render',()=>{
  expect(page).toContain("episode?.episodeKey==='EP0072'&&activeShot==='SHOT02'");
  expect(page).toContain('ep0072Shot02?<Ep0072Shot02RenderPanel');
  expect(page).toContain('ep0072Shot01?<Ep0072Shot01RenderPanel');
  expect(ep0072Shot02Panel).toContain('2c67e4b3-45e2-4fc5-a479-a233ba4005ec');
  expect(ep0072Shot02Panel).toContain('6d05981aba95d94a7a4d7468763fdc578f796a04');
  expect(ep0072Shot02Panel).toContain("base+'/candidates/SHOT02'");
  expect(ep0072Shot02Panel).toContain('exact.durationInFrames!==1594');
  expect(ep0072Shot02Panel).not.toContain('confirmCpuRender:true');
 });
 it('requires explicit audited confirmation, exact two-lock receipt and no assembly',()=>{
  expect(ep0072Shot02Panel).toContain('window.confirm');
  expect(ep0072Shot02Panel).toContain("directorMutation(base+'/locks/SHOT02'");
  expect(ep0072Shot02Panel).toContain('renderId:APPROVED_RENDER,confirmLock:true');
  expect(ep0072Shot02Panel).toContain("film.state!=='ASSEMBLY_REQUIRED'");
  expect(ep0072Shot02Panel).toContain('film.locks[0].renderId!==PREVIOUS_RENDER');
  expect(ep0072Shot02Panel).toContain('film.locks[1].renderId!==APPROVED_RENDER');
  expect(ep0072Shot02Panel).toContain('film.videoUrl!==null');
  expect(page).toContain('No combined MP4 has been assembled.');
 });
});

const ep0072Shot03Panel=readFileSync(new URL('../components/Ep0072Shot03RenderPanel.tsx',import.meta.url),'utf8');
describe('EP0072 SHOT03 exact V5 historical approval',()=>{
 it('retrieves only the existing exact V5 MP4, independent of the current application SHA',()=>{
  expect(page).toContain('ep0072Shot03?<Ep0072Shot03RenderPanel');
  expect(ep0072Shot03Panel).toContain('78328b4d-6d3f-48e9-8ea9-5dc4beb86500');
  expect(ep0072Shot03Panel).toContain('201ae58d7c65018858e13118af43aa2956e3be0f');
  expect(ep0072Shot03Panel).toContain("base+'/candidates/SHOT03'");
  expect(ep0072Shot03Panel).toContain('exact.durationInFrames!==846');
  expect(ep0072Shot03Panel).not.toContain('confirmCpuRender:true');
 });
 it('requires explicit audited manual lock and the exact three-lock receipt without assembly',()=>{
  expect(ep0072Shot03Panel).toContain('window.confirm');
  expect(ep0072Shot03Panel).toContain("directorMutation(base+'/locks/SHOT03'");
  expect(ep0072Shot03Panel).toContain('renderId:APPROVED_RENDER,confirmLock:true');
  expect(ep0072Shot03Panel).toContain('film.locks.length!==3');
  expect(ep0072Shot03Panel).toContain('film.locks[1].renderId!==SECOND_RENDER');
  expect(ep0072Shot03Panel).toContain('film.locks[2].renderId!==APPROVED_RENDER');
  expect(ep0072Shot03Panel).toContain('film.videoUrl!==null');
  expect(ep0072Shot03Panel).toContain('locked:true,canLock:false');
  expect(ep0072Shot03Panel).toContain('Lock SHOT03 V5');
 });
});

const ep0072Shot04Panel=readFileSync(new URL('../components/Ep0072Shot04RenderPanel.tsx',import.meta.url),'utf8');
describe('EP0072 SHOT04 protected Director render',()=>{
 it('exposes dedicated render panel and requires current voice and explicit consent',()=>{
  expect(page).toContain('ep0072Shot04?<Ep0072Shot04RenderPanel');
  expect(ep0072Shot04Panel).toContain('EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL');
  expect(ep0072Shot04Panel).toContain("'/shots/SHOT04'");
  expect(ep0072Shot04Panel).toContain('directorVoice.selectedTakeId===ready?.selectedTakeId');
  expect(ep0072Shot04Panel).toContain('window.confirm');
  expect(ep0072Shot04Panel).toContain('confirmCpuRender:true');
  expect(ep0072Shot04Panel).toContain('maximumFrames:ready.durationInFrames');
  expect(ep0072Shot04Panel).toContain('Render SHOT04');
  expect(ep0072Shot04Panel).not.toContain('/voice/generate');
 });
});
