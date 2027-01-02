import {describe,it,expect} from 'vitest';
import {readFileSync} from 'node:fs';
const page=readFileSync(new URL('./DirectorQuietEpisodePage.tsx',import.meta.url),'utf8');
const app=readFileSync(new URL('../routes/resolvePage.tsx',import.meta.url),'utf8');
const chatSwitch=readFileSync(new URL('../lib/directorChat.ts',import.meta.url),'utf8');
const nativeShot=readFileSync(new URL('./EpisodeShotWorkspacePage.tsx',import.meta.url),'utf8');
describe('MediaOS minimal Director surface is built from exact native operations',()=>{
  it('keeps the Director Chat hidden but intact behind one switch',()=>{
    expect(chatSwitch).toContain('DIRECTOR_CHAT_VISIBLE: boolean = false');
    expect(page).toContain('{DIRECTOR_CHAT_VISIBLE&&<DirectorShotChat');
    expect(nativeShot).toContain('{DIRECTOR_CHAT_VISIBLE && <div id="native-director-shot-chat"');
    expect(page.match(/<DirectorShotChat\b/g)).toHaveLength(1);
    expect(page).toMatch(/<DirectorShotChat[^>]*shotKey=\{activeShot\}/);
  });
  it('preserves episode selector and sends imported packages to one quiet screen',()=>{
    expect(app).toContain('EpisodeSelectorPage');
    expect(app).toContain('DirectorQuietEpisodePage');
    expect(app).toContain("?? <EpisodeSelectorPage />");
  });
  it('shows only a script editor, ElevenLabs, render and full film without factory panels',()=>{
    expect(page).toContain('aria-label="SHOT narration"');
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
    expect(page).toContain('progress.map((shot,index)=>');
  });
});

describe('Long episode Full Video remains one player and non-blocking',()=>{
  it('keeps checking for one full master when consecutive locked clips exist',()=>{
    expect(page).toContain("film?.state==='READY'");
    expect(page).toContain("film?.state==='ASSEMBLY_FAILED'");
    expect(page).toContain('(film?.locks.length??0)<2');
    expect(page).toContain('window.setInterval');
    expect(page).toContain('window.clearInterval');
    expect(page).toContain('Joining the locked SHOTs. The video appears here by itself.');
    expect(page).toContain('src={fullUrl}');
    expect(page).toContain('key={fullUrl}');
  });
  it('offers retry only after failure, never a new paid Remotion job',()=>{
    expect(page).toContain("film?.state==='ASSEMBLY_FAILED'");
    expect(page).toContain("root+'/film/retry'");
    expect(page).toContain('confirmRetry:true');
    expect(page).toContain('All locked SHOT MP4s are safe.');
    expect(page).toContain('no new Remotion or ElevenLabs call');
  });
});

describe('Director sees only one current SHOT preview and one Full Video tab',()=>{
  it('never shows a visible render-version history or older video label',()=>{
    expect(page).toContain('const selectedVideo=locked');
    expect(page).toContain('lockedVideoUrl(locked.renderId)');
    expect(page).toContain('scopedVideos.find(item=>item.canLock)');
    expect(page).toContain('src={shotVideoUrl}');
    expect(page).not.toContain('savedRenders.map(');
    expect(page).not.toContain('Earlier completed video');
    expect(page).not.toContain('Earlier source versions');
    expect(page).not.toContain('Saved version ');
    expect(page).not.toContain('Existing videos & Lock');
  });
  it('Full Video shows only latest Director-locked SHOTs and one assembled film player',()=>{
    expect(page).toContain("['FULL','Full Video']");
    expect(page).toContain('src={fullUrl}');
    expect(page).toContain('key={fullUrl}');
    expect(page).not.toContain('lockedClipsToPreview=(film?.locks??[]).filter');
    expect(page).not.toContain('!(film?.renderIds??[]).includes(item.renderId)');
    expect(page).not.toContain('lockedClipsToPreview.map(item=>');
    expect(page).not.toContain('src={lockedVideoUrl(item.renderId)}');
    expect(page).toContain('Locked');
  });
  it('does not auto lock or start any new paid render from the Full Video tab',()=>{
    expect(page).toContain('lockShot(selectedVideo.renderId)');
    expect(page).toContain('confirmLock:true');
    expect(page).toContain('Render a new video');
    expect(page).toContain('open={!checkingSaved&&!shotVideoUrl}');
    expect(page).toContain('confirmCpuRender:true');
    expect(page).toContain('I approve one paid video render');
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
    expect(page).toContain("r.status===404?null:result<FilmState>(r)");
    expect(page).toContain("const target=episode?.episodeKey==='EP004'?compositions[activeShot]:premiumShot?(activeShot==='SHOT12'?'EP005-SHOT12-REUSE-FINALE-V1-VISUAL':activeShot==='SHOT11'?'EP005-SHOT11-DELIVERY-COST-V1-VISUAL':activeShot==='SHOT10'?'EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL':activeShot==='SHOT09'?'EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL':activeShot==='SHOT08'?'EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL':activeShot==='SHOT07'?'EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL':activeShot==='SHOT06'?'EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL':activeShot==='SHOT05'?'EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL':activeShot==='SHOT04'?'EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL':activeShot==='SHOT03'?'EP005-SHOT03-COLD-CACHE-V1-VISUAL':activeShot==='SHOT02'?'EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL':'EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'):undefined;");
    expect(page).toContain('Full Video is not set up for this episode.');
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

describe('Retired episodes leave no trace on the Director screen',()=>{
  it('keeps the shared scene panel as the only path next to EP004 and EP005',()=>{
    expect(page).not.toMatch(/EP00(?:6|7|72)\b|Ep00(?:6|7|72)Shot/);
    expect(page).toContain('{authoredShot&&<AuthoredSceneRenderPanel');
    expect(page).toContain("!['EP001','EP002','EP003'].includes(episode.episodeKey)");
  });
});
