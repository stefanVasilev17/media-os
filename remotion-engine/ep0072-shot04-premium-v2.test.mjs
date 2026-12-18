import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {ASSET_CATALOG,localPorts} from './src/cinematic-v4/catalog.ts';
import {MODELS} from './src/cinematic-v4/geometry.ts';
const read=p=>readFileSync(new URL(p,import.meta.url));
const pins={
 './src/cinematic-v4/Asset.tsx':'9ecc88a98954d9442e7cba3fcac25bb71624ec92',
 './src/cinematic-v4/catalog.ts':'bf7369a188509cd18da8afc6856d7d3a3f465fc8',
 './src/cinematic-v4/geometry.ts':'8c7ce49491ebb41578bad9f7f39c583d9e113d37',
 './src/cinematic-v3/StudioLighting.tsx':'828e490ffededfe84b354cbc95ea0326b617974f'
};
test('SHOT04 V2 reuses immutable library assets, not duplicated geometry',()=>{
 for(const [p,expected] of Object.entries(pins)){
  const bytes=read(p),sha=createHash('sha1').update('blob '+bytes.length+'\0').update(bytes).digest('hex');
  assert.equal(sha,expected,p);
 }
 const scene=read('./src/episodes/ep0072/Shot04GeneratedScene.tsx').toString();
 for(const id of ['payment-card@1','payment-terminal@1']){
  assert.equal(ASSET_CATALOG[id][1],'payments');
  assert.ok(MODELS[id]().length>5);
  assert.match(scene,new RegExp('id="'+id+'"'));
 }
 assert.ok(localPorts('payment-terminal@1').length===2);
 assert.ok(scene.includes('ATPremiumPaymentAssetsV4'));
 assert.ok(scene.includes('if(frame<HOLD)'));
 assert.ok(scene.includes('opacity:s.predecessorOpacity'));
 assert.ok(scene.includes('phase={s.clock}'));
 assert.ok(!scene.includes('state="success"'));
});
