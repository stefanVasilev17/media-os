import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {ASSET_CATALOG, candidates, existingV3} from './src/cinematic-v4/catalog.ts';
import {ASSETS} from './src/cinematic-v3/assetRegistry.ts';

const raw=readFileSync(new URL('../backend/src/main/resources/episode-production/remotion-cinematic-assets-v1.json',import.meta.url));
const registry=JSON.parse(raw);
const expected=[...existingV3,...candidates];
test('Java catalog covers every exact Remotion model version once, with matching aliases and capabilities',()=>{
  assert.equal(registry.assets.length,26);
  assert.deepEqual(registry.assets.map(e=>e.assetId).sort(),expected.map(e=>e.assetId).sort());
  for(const entry of expected){
    const row=registry.assets.find(e=>e.assetId===entry.assetId);
    assert.deepEqual(row.aliases,entry.aliases);
    assert.deepEqual(row.capabilities,entry.capabilities);
    assert.equal(row.version,entry.version);
    assert.equal(row.sourcePath,entry.sourcePath);
    assert.equal(row.status,'EXISTING_REQUIRES_DIRECTOR_REVIEW');
    assert.equal(row.component,entry.version==='3'?'PremiumAsset':'AssetV4');
    assert.equal(row.title,entry.version==='3'?ASSETS[entry.assetId].title:ASSET_CATALOG[entry.assetId][0]);
    assert.equal(row.role,entry.version==='3'?ASSETS[entry.assetId].kind:ASSET_CATALOG[entry.assetId][1]);
    assert.equal(row.gitBlobSha,registry.dependencies.find(x=>x.path===row.sourcePath).gitBlobSha);
  }
});
test('all eight source dependencies match their immutable Git blob content',()=>{
  assert.equal(registry.sourceCommit,'f83cbbc4e49481c74ca126f81dfe8df8b19ac515');
  assert.equal(registry.dependencies.length,8);
  assert.equal(new Set(registry.dependencies.map(d=>d.path)).size,8);
  for(const {path,gitBlobSha} of registry.dependencies){
    const bytes=readFileSync(new URL('../'+path,import.meta.url));
    assert.equal(createHash('sha1').update('blob '+bytes.length+'\0').update(bytes).digest('hex'),gitBlobSha,path);
  }
});
