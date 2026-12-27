// Exact V8 graph adapter, candidate only. No model-authored code.
import {validatePlan} from './scene-plan-schema.mjs';
import {validateUniversalGraph} from './universal-scene-graph.mjs';
import {projectUniversalFrame} from './universal-scene-projection.mjs';
import {approvedAsset,approvedNativeProfiles,approvedFlatProfiles,EP003_DATABASE} from './universal-scene-assets.mjs';
const S=1.25,B='#78CEE9',C='#4FEFF2';
const fail=()=>{throw Error('PACKAGE_V8_GRAPH_OR_TIMING_INVALID')};
const require=ok=>{if(!ok)fail()};
export const cueIds=Object.freeze(['SHOT04-B01','SHOT04-B02','SHOT04-B03','SHOT04-B04','SHOT04-B05','SHOT04-B06']);
export function v8Cues(cueFrames,frames){
 require(Number.isInteger(frames)&&frames<=9054&&cueFrames&&Object.keys(cueFrames).length===6);
 let start=54;
 return [...cueIds,null].map((id,i)=>{
  const end=id===null?frames:cueFrames[id];
  require(Number.isInteger(end)&&end>start&&end<=frames);
  const c={id:'beat-'+(i+1),startFrame:start,endFrame:end-1};start=end;return c;
 });
}
function box(id,x,y,w,h,color,text){
 const properties={x:(x+w/2)*S,y:(y+h/2)*S,width:w*S,height:h*S,scale:1,rotationZ:0,opacity:1,color,...(text==null?{}:{text})};
 return {id,kind:'container',properties};
}
function connector(id,from,to){return {id,kind:'connector',properties:{from,to,color:C,width:5,opacity:1}}}
export function v8BaseNodes(plan){
 const p=validatePlan(plan);require(p.version===8);
 const nodes=[
  box('v8-send',166,124,381,77,B,p.modules[0].title),
  box('v8-check',627,124,362,77,B,p.modules[1].title),
  box('v8-result',1078,124,p.resultWidth??291,77,C,p.modules[2].title),
  box('v8-verifier',446,284,645,117,B,'Bank or payment system')
 ];
 for(let i=1;i<=3;i++){
  const x=476+(i-1)*292;
  nodes.push(box('v8-proof-'+i,x-70,467,142,52,C,'Proof'),box('v8-card-'+i,x-98,558,196,106,i===3?'#A9A7EC':B));
 }
 nodes.push(connector('v8-arrow-1','v8-send','v8-check'),connector('v8-arrow-2','v8-check','v8-result'));
 for(let i=1;i<=3;i++)nodes.push(connector('v8-link-'+i,'v8-card-'+i,'v8-verifier'));
 return nodes;
}
export function validatePackageV8Graph(graph,plan,cueFrames,frames){
 const g=validateUniversalGraph(graph,approvedAsset),cues=v8Cues(cueFrames,frames);
 require(g.frames===frames&&g.cueIds.length===cues.length&&cues.every(c=>g.cueIds.includes(c.id)));
 const base=new Map(v8BaseNodes(plan).map(n=>[n.id,n]));
 const ids=new Set(g.nodes.map(n=>n.id));
 for(const n of g.nodes){
  if(!n.id.startsWith('v8-'))continue;
  const old=base.get(n.id),p=n.properties;
  require(old&&n.kind===old.kind&&n.parent==null&&n.asset==null);
  require(Object.keys(p).length===Object.keys(old.properties).length&&Object.keys(old.properties).every(k=>Object.hasOwn(p,k)));
  if(n.kind==='connector')require(p.from===old.properties.from&&p.to===old.properties.to);
  else if(Object.hasOwn(p,'text'))require(p.text.length<=48);
 }
 for(let i=1;i<=3;i++)require(!ids.has('v8-link-'+i)||ids.has('v8-proof-'+i));
 projectUniversalFrame(g,0,cues,EP003_DATABASE.id,EP003_DATABASE.blobSha,approvedNativeProfiles,approvedFlatProfiles);
 return {graph:g,cues};
}
// Keep packet timing on the original arc, then deform only the sampled position.
export function v8PacketPoint(points,t,warp){
 const lengths=points.slice(1).map((p,i)=>Math.hypot(p[0]-points[i][0],p[1]-points[i][1]));
 const clamp=x=>Math.max(0,Math.min(1,x));
 const project=p=>warp?warp(p[0],p[1]):p;
 let d=clamp(t)*lengths.reduce((a,b)=>a+b,0);
 for(let i=0;i<lengths.length;i++){if(d<=lengths[i]||i===lengths.length-1){const f=lengths[i]?clamp(d/lengths[i]):0;return project([points[i][0]+(points[i+1][0]-points[i][0])*f,points[i][1]+(points[i+1][1]-points[i][1])*f]);}d-=lengths[i];}
 return project(points[points.length-1]);
}
export function projectPackageV8Frame(graph,plan,cueFrames,frames,frame){
 const {graph:g,cues}=validatePackageV8Graph(graph,plan,cueFrames,frames);
 const base=new Map(v8BaseNodes(plan).map(n=>[n.id,n.properties]));
 const model=projectUniversalFrame(g,frame,cues,EP003_DATABASE.id,EP003_DATABASE.blobSha,approvedNativeProfiles,approvedFlatProfiles);
 const visual=new Map(model.visual.map(n=>[n.id,n])),connections=new Map(model.connections.map(n=>[n.id,n]));
 const point=(id,x,y)=>{
  const b=base.get(id),v=visual.get(id);
  if(!b||!v)return [x,y];
  const [a,c,d,e,tx,ty]=v.matrix;
  const dx=(x-b.x/S)*v.width/b.width,dy=(y-b.y/S)*v.height/b.height;
  return [a*dx+d*dy+tx/S,c*dx+e*dy+ty/S];
 };
 const box=id=>{
  const b=base.get(id),v=visual.get(id);
  if(!v)return {visible:false};
  const [a,c,d,e,tx,ty]=v.matrix;
  const w=v.width/b.width,h=v.height/b.height;
  const unchanged=a===1&&c===0&&d===0&&e===1&&tx===b.x&&ty===b.y&&w===1&&h===1;
  return {visible:true,opacity:v.opacity,transform:unchanged?undefined:
   'translate('+tx/S+' '+ty/S+') matrix('+[a,c,d,e,0,0].join(' ')+') scale('+w+' '+h+') translate('+(-b.x/S)+' '+(-b.y/S)+')',
   color:v.properties.color===b.color?undefined:v.properties.color,
   text:v.properties.text===b.text?undefined:v.properties.text};
 };
 const link=id=>{
  const p=connections.get(id);if(!p)return {visible:false};
  return {visible:true,color:p.properties.color===C?undefined:p.properties.color,width:p.properties.width/5,opacity:p.opacity};
 };
 // Keep original curved geometry and phase animation. Deform its points only
 // by interpolation between the actual moved verifier, badge and card anchors.
 const warp=(index,x,y)=>{
  const center=476+(index-1)*292;
  const anchors=[[768,410,'v8-verifier'],[center,467,'v8-proof-'+index],[center,520,'v8-proof-'+index],[center,554,'v8-card-'+index]];
  let j=y<=467?0:y<=520?1:2;
  const a=anchors[j],b=anchors[j+1],t=Math.max(0,Math.min(1,(y-a[1])/(b[1]-a[1])));
  const pa=point(a[2],a[0],a[1]),pb=point(b[2],b[0],b[1]);
  return [x+(pa[0]-a[0])*(1-t)+(pb[0]-b[0])*t,y+(pa[1]-a[1])*(1-t)+(pb[1]-b[1])*t];
 };
 const path=(index,commands,original)=>{
  let changed=false;
  const d=commands.map(([cmd,...values])=>{
   const out=[];for(let i=0;i<values.length;i+=2){const p=warp(index,values[i],values[i+1]);changed||=p[0]!==values[i]||p[1]!==values[i+1];out.push(...p)}
   return cmd+out.join(' ');
  }).join(' ');
  return changed?d:original;
 };
 const camera=model.cameraMatrix;
 const cameraTransform=camera.every((v,i)=>v===[1,0,0,1,0,0][i])?undefined:
  'matrix('+[...camera.slice(0,4),camera[4]/S,camera[5]/S].join(' ')+')';
 return {box,link,point,warp,path,cameraTransform,legacyIds:[...base.keys()]};
}
