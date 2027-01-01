import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read=p=>readFileSync(new URL(p,import.meta.url),'utf8');
test('package SHOT pages are derived from data and chat remounts on package/shot change',()=>{
  const page=read('./DirectorQuietEpisodePage.tsx');
  assert.match(page,/shotProgress\(episode\?\.shots/);
  assert.match(page,/importedEpisodeRoute\(packageId,shotKey\)/);
  assert.equal((page.match(/<DirectorShotChat\b/g)||[]).length,1);
  assert.match(page,/<DirectorShotChat key=\{packageId\+':'\+activeShot\}/);
});
test('chat requests exact SHOT and requires explicit paid and render decisions',()=>{
  const chat=read('../components/DirectorShotChat.tsx');
  const history=read('../components/PackageShotSceneChat.tsx');
  assert.match(chat,/const shot='\/shots\/'\+encodeURIComponent\(shotKey\)\+'\/scene-chat\//);
  assert.match(chat,/encodeURIComponent\(packageId\)\+shot\+'coding-revisions'/);
  assert.match(chat,/parentRevisionId:current\?\.id\?\?null/);
  assert.match(chat,/X-MediaOS-AI-Max-Charge-Micros/);
  assert.match(chat,/token:pending\.preview\.token/);
  assert.match(history,/DIRECTOR_APPROVE_VIDEO_RENDER/);
  assert.match(history,/DIRECTOR_LOCK_VIDEO/);
  assert.doesNotMatch(history,/<textarea/);
});
test('native SHOT page has one paid chat, retains video controls, and keeps manual history separate',()=>{
  const page=read('./EpisodeShotWorkspacePage.tsx');
  assert.equal((page.match(/<DirectorShotChat\b/g)||[]).length,1);
  assert.match(page,/<DirectorShotChat key=\{episodeId\+':'\+shotKey\}/);
  assert.match(page,/<RevisionVideoPanel/);
  assert.doesNotMatch(page,/<ShotRevisionAgentPage/);
  const manual=read('./ShotRevisionAgentPage.tsx');
  assert.match(manual,/state\.messages\.map/);
  assert.match(manual,/shotRevisionApi\.lock/);
  assert.doesNotMatch(manual,/shotRevisionApi\.(preview|generate)/);
  assert.match(read('../components/DirectorShotChat.tsx'),/encodeURIComponent\(episodeId\)\+shot\+'revisions'/);
});

test('selected coding draft cannot render the original by accident',()=>{
  const native=read('./EpisodeShotWorkspacePage.tsx');
  const panel=read('../components/RevisionVideoPanel.tsx');
  const imported=read('./DirectorQuietEpisodePage.tsx');
  const chat=read('../components/DirectorShotChat.tsx');
  assert.match(native,/codingRevisionId=\{codingRevisionId\}/);
  assert.match(panel,/const blocker = codingRevisionId \?/);
  assert.match(imported,/\{selectedUnadmitted\?<p role="status">/);
  assert.match(chat,/onSelection\?\.\(id,legacyRender\)/);
});
