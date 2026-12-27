import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {SEMANTIC_PILL,PRIMARY_NODE,EP003_DATABASE,approvedNativeProfiles,approvedAsset} from './universal-scene-assets.mjs';
test('approved graph adapter matches actual legacy reuse authority and exact source',()=>{
 const catalog=JSON.parse(readFileSync(new URL('../backend/src/main/resources/episode-production/remotion-reusable-assets-v1.json',import.meta.url),'utf8'));
 for(const p of [SEMANTIC_PILL,PRIMARY_NODE]){
 const source=catalog.assets.find(a=>a.assetId===p.component);
 assert.equal(source.status,p.status);assert.equal(source.gitBlobSha,p.blobSha);
 const sourcePath=p===PRIMARY_NODE?'remotion-engine/src/components/architectural-thinking/ATArchitecturePrimitivesLegacyV1.tsx':source.sourcePath;
 const raw=readFileSync(new URL('../'+sourcePath,import.meta.url));
 assert.equal(createHash('sha1').update('blob '+raw.length+'\0').update(raw).digest('hex'),p.blobSha);
 const java=readFileSync(new URL('../backend/src/main/java/com/architecturalthinking/mediaos/control/UniversalSceneAssetCatalog.java',import.meta.url),'utf8');
 const sql=readFileSync(new URL('../backend/src/main/resources/db/migration/V178__universal_scene_content_history.sql',import.meta.url),'utf8');
 for(const key of [p.id,p.blobSha]){assert.ok(java.includes('"'+key+'"'));assert.ok(sql.includes("'"+key+"'"));}
 const props=java.match(/Set\.of\(([^)]+)\)/)[1].match(/"[^"]+"/g).map(s=>JSON.parse(s));
 assert.deepEqual([...props].sort(),[...p.properties].sort());
 }
 // The historical node imports the exact already-verified ATVisualPrimitives dependency.
});

test('seven approved graph profiles exactly match source pin and SQL pairs',()=>{
 const java=readFileSync(new URL('../backend/src/main/java/com/architecturalthinking/mediaos/control/UniversalSceneAssetCatalog.java',import.meta.url),'utf8');
 const sql=readFileSync(new URL('../backend/src/main/resources/db/migration/V178__universal_scene_content_history.sql',import.meta.url),'utf8');
 const catalog=readFileSync(new URL('src/cinematic-v4/catalog.ts',import.meta.url),'utf8');
 const source=readFileSync(new URL('src/cinematic-v4/Asset.tsx',import.meta.url));
 const sha=createHash('sha1').update('blob '+source.length+'\0').update(source).digest('hex');
 assert.equal(Object.keys(approvedNativeProfiles).length,6);
 assert.ok(java.includes('NATIVE_PROPERTIES=Set.of("x","y","z","scale","rotationX","rotationY","rotationZ","startFrame","endFrame")'));
 for(const [id,p] of Object.entries(approvedNativeProfiles)){
  assert.equal(p.blobSha,sha);assert.ok(approvedAsset({id,blobSha:sha}));
  assert.ok(java.includes('"'+id+'"')&&sql.includes("'"+id+"'")&&java.includes('"'+sha+'"')&&sql.includes("'"+sha+"'"));
  const line=catalog.split('\n').find(l=>l.trim().startsWith("'"+id+"'"));
  assert.ok(line);
  const declaration=java.split('\n').find(l=>l.includes('new Profile("'+id+'"'));
  assert.ok(declaration?.includes(',true,'+p.ports.length+',NATIVE_PROPERTIES)'));
  const ports=line.slice(line.indexOf('],[')+2).replace(/,?\s*$/,'').replace(/\]$/,'');
  assert.deepEqual((ports.match(/-?(?:\d+(?:\.\d+)?|\.\d+)/g)??[]).map(Number),p.ports.flat());
 }
 assert.ok(approvedAsset(EP003_DATABASE));assert.ok(java.includes('"'+EP003_DATABASE.id+'"')&&sql.includes("'"+EP003_DATABASE.id+"'"));
 assert.equal(approvedAsset({id:'traffic-router@4',blobSha:sha}),false);
});
