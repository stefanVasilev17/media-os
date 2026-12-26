import {test} from 'node:test';
import assert from 'node:assert/strict';
import {validateUniversalGraph,parseUniversalGraph} from './universal-scene-graph.mjs';
const asset={id:'database@1',blobSha:'a'.repeat(40)};
const trusted=a=>a.id===asset.id&&a.blobSha===asset.blobSha;
const graph=()=>({version:'00000000-0000-4000-8000-000000000001',parentVersion:null,shot:'00000000-0000-4000-8000-000000000002',voiceSha256:'b'.repeat(64),frames:1593,cueIds:['proof-cue'],nodes:[
 {id:'architecture',kind:'group',properties:{}},
 {id:'card',kind:'container',parent:'architecture',properties:{width:360,height:120,text:'Proof',color:'#334488',secondaryColor:'#7744AA'}},
 {id:'db',kind:'asset',parent:'architecture',asset:{...asset},properties:{x:900,scale:1.2}},
 {id:'request',kind:'connector',properties:{from:'card',to:'db',packet:'request',speed:.5}},
 {id:'camera',kind:'camera',properties:{zoom:1,rotationY:.4}},
 {id:'motion',kind:'animation',properties:{target:'db',property:'x',cue:'proof-cue',easing:'easeInOut',keyframes:[{frame:10,value:900},{frame:70,value:950}]}}
]});
test('valid graph retains exact voice, timeline and asset identities',()=>{const g=graph();assert.equal(validateUniversalGraph(g,trusted),g);assert.equal(g.frames,1593);});
const cases={
 'forged asset pin':g=>g.nodes[2].asset.blobSha='c'.repeat(40),
 'unknown kind':g=>g.nodes[1].kind='script',
 'executable property':g=>g.nodes[1].properties.script='alert(1)',
 'external URL color':g=>g.nodes[1].properties.color='url(https://example.com)',
 'negative width':g=>g.nodes[1].properties.width=-1,
 'nonfinite number':g=>g.nodes[2].properties.x=Infinity,
 'duplicate id':g=>g.nodes.push(structuredClone(g.nodes[2])),
 'missing parent':g=>g.nodes[1].parent='missing',
 'hierarchy cycle':g=>g.nodes[0].parent='architecture',
 'missing endpoint':g=>g.nodes[3].properties.to='missing',
 'self connector':g=>g.nodes[3].properties.to='card',
 'unsupported packet':g=>g.nodes[3].properties.packet='execute',
 'missing cue':g=>g.nodes[5].properties.cue='other',
 'out of frame range':g=>g.nodes[5].properties.keyframes[1].frame=1593,
 'unordered keyframes':g=>g.nodes[5].properties.keyframes[1].frame=5,
 'unsupported animation target property':g=>g.nodes[5].properties.property='zoom',
 'duplicate camera':g=>g.nodes.push({id:'otherCamera',kind:'camera',properties:{}}),
 'untrusted scene field':g=>g.approved='true',
 'oversized text':g=>g.nodes[1].properties.text='x'.repeat(513),
 'invalid parent version':g=>g.parentVersion=g.version,
 'duplicate cues':g=>g.cueIds.push('proof-cue'),
 'unknown node field':g=>g.nodes[1].source='code',
};
for(const [name,mutate] of Object.entries(cases))test('reject '+name,()=>{const g=graph();mutate(g);assert.throws(()=>validateUniversalGraph(g,trusted),/UNIVERSAL_SCENE_GRAPH_INVALID/);});
test('missing trusted asset resolver fails closed',()=>assert.throws(()=>validateUniversalGraph(graph()),/UNIVERSAL_SCENE_GRAPH_INVALID/));

test('strict graph roundtrip',()=>assert.deepEqual(parseUniversalGraph(JSON.stringify(graph()),trusted),graph()));
test('reject duplicate root and escaped nested keys',()=>{
 const raw=JSON.stringify(graph());
 assert.throws(()=>parseUniversalGraph(raw.replace('"frames":1593','"frames":1593,"frames":1593'),trusted),/UNIVERSAL_SCENE_GRAPH_INVALID/);
 assert.throws(()=>parseUniversalGraph(raw.replace('"width":360','"width":360,"\\u0077idth":360'),trusted),/UNIVERSAL_SCENE_GRAPH_INVALID/);
});
test('reject trailing data, oversized bytes and invalid identity suffix',()=>{
 const raw=JSON.stringify(graph());
 for(const v of [raw+'{}',raw+' '.repeat(1048576)])assert.throws(()=>parseUniversalGraph(v,trusted),/UNIVERSAL_SCENE_GRAPH_INVALID/);
 const g=graph();g.version+='\n';assert.throws(()=>validateUniversalGraph(g,trusted),/UNIVERSAL_SCENE_GRAPH_INVALID/);
});
test('reject aggregate keyframe budget even when each node is individually bounded',()=>{
 const g=graph();g.nodes=[{id:'target',kind:'container',properties:{}}];g.cueIds=Array.from({length:512},(_,i)=>'c'.repeat(120)+i);
 for(let i=0;i<127;i++)g.nodes.push({id:'animation'+i,kind:'animation',properties:{target:'target',property:'x',keyframes:Array.from({length:128},(_,frame)=>({frame,value:frame}))}});
 assert.throws(()=>validateUniversalGraph(g,trusted),/UNIVERSAL_SCENE_GRAPH_INVALID/);
});
