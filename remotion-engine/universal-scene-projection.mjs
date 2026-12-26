// Pure frame projection. Call only after validateUniversalGraph and trusted asset resolution.
export function projectUniversalFrame(graph,frame,cues,assetId,assetSha){
 const fail=()=>{throw Error("UNIVERSAL_VISUAL_CAPABILITY_OR_TIMING_INVALID")};
 const require=x=>{if(!x)fail()};
 const active=(p,f)=>f>=(p.startFrame??0)&&f<=(p.endFrame??graph.frames-1);
 const keys={
  group:"x y scale rotationZ opacity startFrame endFrame",
  asset:"x y width height scale rotationZ opacity startFrame endFrame",
  container:"x y width height scale rotationZ opacity startFrame endFrame color secondaryColor gradient text fontSize fontWeight alignment fontFamily",
  text:"x y width height scale rotationZ opacity startFrame endFrame color text fontSize fontWeight alignment fontFamily",
  connector:"from to color width speed packet easing label startFrame endFrame opacity",
  animation:"target property keyframes easing cue startFrame endFrame",
  camera:"x y rotationZ zoom startFrame endFrame"
 };
 require(Number.isInteger(frame)&&frame>=0&&frame<graph.frames&&Array.isArray(cues)&&cues.length===graph.cueIds.length);
 const cueMap=new Map();
 for(const cue of cues){
  require(cue&&Object.keys(cue).length===3&&graph.cueIds.includes(cue.id)&&!cueMap.has(cue.id)&&Number.isInteger(cue.startFrame)&&Number.isInteger(cue.endFrame)&&cue.startFrame>=0&&cue.startFrame<=cue.endFrame&&cue.endFrame<graph.frames);
  cueMap.set(cue.id,cue);
 }
 const nodes=new Map(graph.nodes.map(n=>[n.id,n]));
 const props=new Map(graph.nodes.map(n=>[n.id,{...n.properties}]));
 const tracks=new Set();
 const ease=(t,k)=>k==="easeIn"?t*t:k==="easeOut"?1-(1-t)*(1-t):k==="easeInOut"?t*t*(3-2*t):t;
 for(const n of graph.nodes){
  require(Object.keys(n.properties).every(k=>keys[n.kind]?.split(" ").includes(k)));
  if(n.kind==="asset")require(n.asset.id===assetId&&n.asset.blobSha===assetSha);
  if(n.kind==="animation"){
   const p=n.properties,t=nodes.get(p.target),track=p.target+":"+p.property;
   require(t&&keys[t.kind].split(" ").includes(p.property)&&["x","y","scale","rotationZ","opacity","zoom"].includes(p.property)&&!tracks.has(track));
   tracks.add(track);
   const k=p.keyframes,first=k[0],last=k[k.length-1];
   require(first.frame>=(p.startFrame??0)&&last.frame<=(p.endFrame??graph.frames-1));
   if(p.cue){const cue=cueMap.get(p.cue);require(cue&&first.frame>=cue.startFrame&&last.frame<=cue.endFrame);}
   if(!active(p,frame)||frame<first.frame)continue;
   let value=last.value;
   for(let i=1;i<k.length;i++){if(frame<=k[i].frame){const a=k[i-1],b=k[i];value=a.value+(b.value-a.value)*ease((frame-a.frame)/(b.frame-a.frame),p.easing);break;}}
   props.get(p.target)[p.property]=value;
  }
 }
 const mul=(a,b)=>[a[0]*b[0]+a[2]*b[1],a[1]*b[0]+a[3]*b[1],a[0]*b[2]+a[2]*b[3],a[1]*b[2]+a[3]*b[3],a[0]*b[4]+a[2]*b[5]+a[4],a[1]*b[4]+a[3]*b[5]+a[5]];
 const transform=(x,y,s,r)=>[Math.cos(r)*s,Math.sin(r)*s,-Math.sin(r)*s,Math.cos(r)*s,x,y];
 const world=new Map();
 function resolve(n){
  if(world.has(n.id))return world.get(n.id);
  const p=props.get(n.id),parent=n.parent?resolve(nodes.get(n.parent)):null;
  const local=transform(p.x??0,p.y??0,p.scale??1,p.rotationZ??0);
  const result={matrix:parent?mul(parent.matrix,local):local,opacity:(p.opacity??1)*(parent?.opacity??1),visible:active(p,frame)&&(parent?.visible??true)};
  require(result.matrix.every(Number.isFinite)&&Math.hypot(result.matrix[0],result.matrix[1])<=100&&Math.max(Math.abs(result.matrix[4]),Math.abs(result.matrix[5]))<=32768);
  world.set(n.id,result);return result;
 }
 const visual=[];
 for(const n of graph.nodes)if(["group","asset","container","text"].includes(n.kind)){
  const w=resolve(n),p=props.get(n.id);
  if(n.kind!=="group"&&w.visible)visual.push({id:n.id,kind:n.kind,properties:p,matrix:w.matrix,opacity:w.opacity,width:p.width??(n.kind==="asset"?252:300),height:p.height??(n.kind==="asset"?280:120)});
 }
 const visibleById=new Map(visual.map(v=>[v.id,v]));
 const edge=(v,target)=>{
  const [a,b,c,d,x,y]=v.matrix,dx=target[0]-x,dy=target[1]-y,det=a*d-b*c;
  require(Number.isFinite(det)&&det>0);
  const lx=(d*dx-c*dy)/det,ly=(-b*dx+a*dy)/det;
  const factor=Math.min(1,lx===0?Infinity:v.width/(2*Math.abs(lx)),ly===0?Infinity:v.height/(2*Math.abs(ly)));
  return [x+dx*factor,y+dy*factor];
 };
 const connections=[];
 for(const n of graph.nodes)if(n.kind==="connector"){
  const p=props.get(n.id),a=resolve(nodes.get(p.from)),b=resolve(nodes.get(p.to));
  if(!active(p,frame)||!a.visible||!b.visible)continue;
  const av=visibleById.get(p.from),bv=visibleById.get(p.to);require(av&&bv);
  const start=edge(av,[b.matrix[4],b.matrix[5]]),end=edge(bv,[a.matrix[4],a.matrix[5]]);
  if(Math.hypot(end[0]-start[0],end[1]-start[1])<.01)continue;
  const phase=ease(((frame-(p.startFrame??0))*(p.speed??1)/60)%1,p.easing);
  connections.push({id:n.id,properties:p,start,end,point:[start[0]+(end[0]-start[0])*phase,start[1]+(end[1]-start[1])*phase],opacity:(p.opacity??1)*Math.min(a.opacity,b.opacity)});
 }
 const camera=graph.nodes.find(n=>n.kind==="camera");
 const p=camera&&active(props.get(camera.id),frame)?props.get(camera.id):{};
 const cameraMatrix=mul(transform(960+(p.x??0),540+(p.y??0),p.zoom??1,p.rotationZ??0),transform(-960,-540,1,0));
 return {visual,connections,cameraMatrix};
}
