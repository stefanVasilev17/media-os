import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('package SHOT pages are derived from data and chat remounts on package/shot change',()=>{
  const page=read('./DirectorQuietEpisodePage.tsx');
  assert.match(page,/episode\.shots\.map/);
  assert.match(page,/importedEpisodeRoute\(packageId,shot\.shotKey\)/);
  assert.match(page,/<PackageShotSceneChat key=\{packageId\+': '\+activeShot\}|<PackageShotSceneChat key=\{packageId\+':'\+activeShot\}/);
});
test('chat requests exact SHOT and requires explicit paid and render decisions',()=>{
  const chat=read('../components/PackageShotSceneChat.tsx');
  assert.match(chat,/encodeURIComponent\(packageId\).*\/shots\/.*encodeURIComponent\(shotKey\)/);
  assert.match(chat,/X-MediaOS-Preview-Authorization/);
  assert.match(chat,/X-MediaOS-AI-Max-Charge-Micros/);
  assert.match(chat,/DIRECTOR_APPROVE_VIDEO_RENDER/);
  assert.match(chat,/DIRECTOR_LOCK_VIDEO/);
  assert.match(chat,/if\(value\.shotKey!==shotKey\)/);
  assert.match(chat,/state\.locked/);
});
test('native SHOT page includes revision chat and refreshes the render controls',()=>{
  const page=read('./EpisodeShotWorkspacePage.tsx');
  assert.match(page,/<ShotRevisionAgentPage/);
  assert.match(page,/onChanged=\{\(\)=>setRevisionRefresh/);
  assert.match(page,/<RevisionVideoPanel/);
});

test('RSA scene chat does not replace the exact EP006 SHOT01 renderer',()=>{
  const page=read('./DirectorQuietEpisodePage.tsx');
  assert.match(page,/\{ep006Shot01\?<Ep006Shot01RenderPanel/);
  assert.match(page,/ep007Shot06&&sceneChatActive\?<p[^>]*>[^<]+<\/p>:ep007Shot06\?<Ep007Shot06RenderPanel/);
});
