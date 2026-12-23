import {test} from 'node:test';
import assert from 'node:assert/strict';
import {probeIsolation} from './candidate-isolation-probe.mjs';

test('missing isolation executable fails closed',()=>{
  assert.deepEqual(probeIsolation({binary:'/definitely-not-an-isolator'}),{supported:false,reason:'ISOLATION_PROBE_FAILED'});
});
test('successful exit without trusted nonce does not establish support',()=>{
  assert.deepEqual(probeIsolation({binary:'/bin/true'}),{supported:false,reason:'ISOLATION_PROBE_FAILED'});
});

test('trusted Worker startup runs synthetic probe with no production environment and does not authorize generated source',async()=>{
  const {readFile}=await import('node:fs/promises');
  const entry=await readFile(new URL('../docker-entrypoint.sh',import.meta.url),'utf8');
  const image=await readFile(new URL('../Dockerfile.remotion-worker',import.meta.url),'utf8');
  assert.match(entry,/env -i PATH=\/usr\/local\/bin:\/usr\/bin:\/bin node \/app\/remotion-engine\/dynamic-scene-runtime\.mjs --probe/);
  const runtime=await readFile(new URL('./dynamic-scene-runtime.mjs',import.meta.url),'utf8');
  assert.match(runtime,/if\(!probeIsolation\(\)\.supported\)return/);
  assert.match(entry,/MEDIAOS_CANDIDATE_ISOLATION_NOT_PROVEN/);
  assert.match(image,/setpriv bubblewrap/);
});
