import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {SEMANTIC_PILL as p} from './universal-scene-assets.mjs';
test('approved graph adapter matches actual legacy reuse authority and exact source',()=>{
 const catalog=JSON.parse(readFileSync(new URL('../backend/src/main/resources/episode-production/remotion-reusable-assets-v1.json',import.meta.url),'utf8'));
 const source=catalog.assets.find(a=>a.assetId===p.component);
 assert.equal(source.status,p.status);assert.equal(source.gitBlobSha,p.blobSha);
 const raw=readFileSync(new URL('../'+source.sourcePath,import.meta.url));
 assert.equal(createHash('sha1').update('blob '+raw.length+'\0').update(raw).digest('hex'),p.blobSha);
 const java=readFileSync(new URL('../backend/src/main/java/com/architecturalthinking/mediaos/control/UniversalSceneAssetCatalog.java',import.meta.url),'utf8');
 const sql=readFileSync(new URL('../backend/src/main/resources/db/migration/V178__universal_scene_content_history.sql',import.meta.url),'utf8');
 for(const key of [p.id,p.blobSha]){assert.ok(java.includes('"'+key+'"'));assert.ok(sql.includes("'"+key+"'"));}
 const props=java.match(/Set\.of\(([^)]+)\)/)[1].match(/"[^"]+"/g).map(s=>JSON.parse(s));
 assert.deepEqual([...props].sort(),[...p.properties].sort());
});
