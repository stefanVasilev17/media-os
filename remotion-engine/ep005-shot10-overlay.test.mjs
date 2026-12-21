import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
const source=await fs.readFile(new URL('./src/episodes/ep005/Shot10GeneratedScene.tsx',import.meta.url),'utf8');
test('SHOT10 V2 contains no duplicate reference heading over the diagram',()=>{
 assert.doesNotMatch(source,/REFERENCE ARCHITECTURE|Not Rockstar’s private configuration/);
 assert.match(source,/Illustrative traffic sample/);
});
test('exact predecessor at frame zero and the metric lab are preserved',()=>{
 assert.ok(source.includes('frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri}'));
 assert.ok(source.includes('<MetricLab m={m}/>'));
 assert.ok(source.includes('Request Hit Ratio'));
 assert.ok(source.includes('49.7%'));
});
