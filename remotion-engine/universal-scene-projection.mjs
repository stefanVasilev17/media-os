// Pure frame projection. Call only after validateUniversalGraph and trusted asset resolution.
export function projectUniversalFrame(graph,frame,cues,assetId,assetSha,nativeProfiles={},flatProfiles={}){
 const fail=()=>{throw Error("UNIVERSAL_VISUAL_CAPABILITY_OR_TIMING_INVALID")};
 const require=x=>{if(!x)fail()};
 const active=(p,f)=>f>=(p.startFrame??0)&&f<=(p.endFrame??graph.frames-1);
 const keys={
  group:"x y scale rotationZ opacity startFrame endFrame",
  asset:"x y width height scale rotationZ opacity startFrame endFrame",
  native3d:"x y z scale rotationX rotationY rotationZ startFrame endFrame",
  container:"x y width height scale rotationZ opacity startFrame endFrame color secondaryColor gradient text fontSize fontWeight alignment fontFamily",
  text:"x y width height scale rotationZ opacity startFrame endFrame color text fontSize fontWeight alignment fontFamily",
  connector:"from to color width speed packet easing label startFrame endFrame opacity",
  animation:"target property keyframes easing cue startFrame endFrame",
  camera:"x y rotationX rotationY rotationZ zoom startFrame endFrame"
 };
 require(Number.isInteger(frame)&&frame>=0&&frame<graph.frames&&Array.isArray(cues)&&cues.length===graph.cueIds.length);
 const cueMap=new Map();
 for(const cue of cues){
  require(cue&&Object.keys(cue).length===3&&graph.cueIds.includes(cue.id)&&!cueMap.has(cue.id)&&Number.isInteger(cue.startFrame)&&Number.isInteger(cue.endFrame)&&cue.startFrame>=0&&cue.startFrame<=cue.endFrame&&cue.endFrame<graph.frames);
  cueMap.set(cue.id,cue);
 }
 const nodes=new Map(graph.nodes.map(n=>[n.id,n]));
 const props=new Map(graph.nodes.map(n=>[n.id,{...n.properties}]));
 const profiles=new Map();
 for(const n of graph.nodes)if(n.kind==="asset"){
  if(n.asset.id===assetId&&n.asset.blobSha===assetSha)continue;
  if(Object.hasOwn(flatProfiles,n.asset.id)){
   require(flatProfiles[n.asset.id].blobSha===n.asset.blobSha);continue;
  }
  const profile=Object.hasOwn(nativeProfiles,n.asset.id)?nativeProfiles[n.asset.id]:null;
  require(profile&&profile.blobSha===n.asset.blobSha&&Array.isArray(profile.ports));
  profiles.set(n.id,profile);
 }
 require(profiles.size<=16);
 const kind=n=>profiles.has(n.id)?"native3d":n.kind;
 const tracks=new Set();
 const ease=(t,k)=>k==="easeIn"?t*t:k==="easeOut"?1-(1-t)*(1-t):k==="easeInOut"?t*t*(3-2*t):t;
 for(const n of graph.nodes){
  const flat=n.kind==="asset"&&Object.hasOwn(flatProfiles,n.asset.id)?flatProfiles[n.asset.id]:null;
  require(Object.keys(n.properties).every(k=>flat?flat.properties.includes(k):keys[kind(n)]?.split(" ").includes(k)));
  if(flat)require(typeof n.properties.label==="string"&&n.properties.label.length<=flat.labelLimit&&n.properties.label.trim().length>0);
  const np=n.properties;
  if(n.kind==="container"&&np.gradient)require(np.color===undefined&&np.secondaryColor===undefined);
  if(n.kind==="connector"){
   const from=nodes.get(np.from),to=nodes.get(np.to);
   require(from.kind!=="group"&&to.kind!=="group");
   if(profiles.has(from.id))require(profiles.get(from.id).ports.length===2);
   if(profiles.has(to.id))require(profiles.get(to.id).ports.length>=1);
   if(!np.packet||np.packet==="none")require(np.speed===undefined&&np.easing===undefined);
  }
  if(profiles.has(n.id)){
   require(Math.abs(np.z??0)<=1000);
   let parent=n;
   while(parent.parent){parent=nodes.get(parent.parent);require((parent.properties.opacity??1)===1);}
  }
  if(n.kind==="animation"){
   const p=n.properties,t=nodes.get(p.target),track=p.target+":"+p.property;
   require(t&&keys[kind(t)].split(" ").includes(p.property)&&["x","y","z","scale","rotationX","rotationY","rotationZ","opacity","zoom"].includes(p.property)&&!tracks.has(track));
   tracks.add(track);
   const k=p.keyframes,first=k[0],last=k[k.length-1];
   require(first.frame>=(p.startFrame??0)&&last.frame<=(p.endFrame??graph.frames-1));
   if(p.cue){const cue=cueMap.get(p.cue);require(cue&&first.frame>=cue.startFrame&&last.frame<=cue.endFrame);}
   if(p.property==="z")require(k.every(v=>Math.abs(v.value)<=1000));
   if(t.kind==="camera"&&["rotationX","rotationY"].includes(p.property))require(k.every(v=>Math.abs(v.value)<=1.2));
   if(p.property==="opacity"&&t.kind==="group"){
    for(const id of profiles.keys()){let ancestor=nodes.get(id);while(ancestor.parent){ancestor=nodes.get(ancestor.parent);require(ancestor.id!==t.id);}}
   }
   if(!active(p,frame)||frame<first.frame)continue;
   let value=last.value;
   for(let i=1;i<k.length;i++){if(frame<=k[i].frame){const a=k[i-1],b=k[i];value=a.value+(b.value-a.value)*ease((frame-a.frame)/(b.frame-a.frame),p.easing);break;}}
   props.get(p.target)[p.property]=value;
  }
 }
 const mul=(a,b)=>[a[0]*b[0]+a[2]*b[1],a[1]*b[0]+a[3]*b[1],a[0]*b[2]+a[2]*b[3],a[1]*b[2]+a[3]*b[3],a[0]*b[4]+a[2]*b[5]+a[4],a[1]*b[4]+a[3]*b[5]+a[5]];
 const transform=(x,y,s,r)=>[Math.cos(r)*s,Math.sin(r)*s,-Math.sin(r)*s,Math.cos(r)*s,x,y];
 const world=new Map();
 function resolve(n,depth=0){
  require(depth<=16);
  if(world.has(n.id))return world.get(n.id);
  const p=props.get(n.id),parent=n.parent?resolve(nodes.get(n.parent),depth+1):null;
  const local=transform(p.x??0,p.y??0,p.scale??1,p.rotationZ??0);
  const result={matrix:parent?mul(parent.matrix,local):local,opacity:(p.opacity??1)*(parent?.opacity??1),visible:active(p,frame)&&(parent?.visible??true)};
  require(result.matrix.every(Number.isFinite)&&Math.hypot(result.matrix[0],result.matrix[1])<=100&&Math.max(Math.abs(result.matrix[4]),Math.abs(result.matrix[5]))<=32768);
  world.set(n.id,result);return result;
 }
 const visual=[],native3d=[],poses=new Map();
 for(const n of graph.nodes)if(["group","asset","container","text"].includes(n.kind)){
  const w=resolve(n),p=props.get(n.id);
  if(profiles.has(n.id)){
   const pose={id:n.id,assetId:n.asset.id,position:[(w.matrix[4]-960)/100,(540-w.matrix[5])/100,(p.z??0)/100],rotation:[p.rotationX??0,p.rotationY??0,-Math.atan2(w.matrix[1],w.matrix[0])],scale:Math.hypot(w.matrix[0],w.matrix[1]),phase:Math.max(0,Math.min(1,(frame-(p.startFrame??0))/Math.max(1,(p.endFrame??graph.frames-1)-(p.startFrame??0))))};
   poses.set(n.id,pose);
   if(w.visible)native3d.push(pose);
  }else if(n.kind!=="group"&&w.visible){
   const flat=n.kind==="asset"&&Object.hasOwn(flatProfiles,n.asset.id)?flatProfiles[n.asset.id]:null;
   visual.push({id:n.id,kind:n.kind,assetId:n.asset?.id,properties:p,matrix:w.matrix,opacity:w.opacity,width:p.width??flat?.width??(n.kind==="asset"?252:300),height:p.height??flat?.height??(n.kind==="asset"?280:120)});
  }
 }
 const visibleById=new Map(visual.map(v=>[v.id,v]));
 const edge=(v,target)=>{
  const [a,b,c,d,x,y]=v.matrix,dx=target[0]-x,dy=target[1]-y,det=a*d-b*c;
  require(Number.isFinite(det)&&det>0);
  const lx=(d*dx-c*dy)/det,ly=(-b*dx+a*dy)/det;
  const factor=Math.min(1,lx===0?Infinity:v.width/(2*Math.abs(lx)),ly===0?Infinity:v.height/(2*Math.abs(ly)));
  return [x+dx*factor,y+dy*factor];
 };
 const cameraNode=graph.nodes.find(n=>n.kind==="camera"),baseCamera=cameraNode?.properties??{};
 require(Math.abs(baseCamera.rotationX??0)<=1.2&&Math.abs(baseCamera.rotationY??0)<=1.2);
 const p=cameraNode&&active(props.get(cameraNode.id),frame)?props.get(cameraNode.id):{};
 const rx=p.rotationX??0,ry=p.rotationY??0,rz=p.rotationZ??0,zoom=p.zoom??1,panX=p.x??0,panY=p.y??0;
 const rotateX=(v,a)=>[v[0],v[1]*Math.cos(a)-v[2]*Math.sin(a),v[1]*Math.sin(a)+v[2]*Math.cos(a)];
 const rotateY=(v,a)=>[v[0]*Math.cos(a)+v[2]*Math.sin(a),v[1],-v[0]*Math.sin(a)+v[2]*Math.cos(a)];
 const rotateZ=(v,a)=>[v[0]*Math.cos(a)-v[1]*Math.sin(a),v[0]*Math.sin(a)+v[1]*Math.cos(a),v[2]];
 const orbit=v=>rotateY(rotateX(rotateZ(v,rz),rx),ry);
 const right=orbit([1,0,0]),up=orbit([0,1,0]),back=orbit([0,0,1]);
 const position=back.map((v,i)=>v*20-right[i]*panX/(100*zoom)+up[i]*panY/(100*zoom));
 const dot=(a,b)=>a.reduce((sum,v,i)=>sum+v*b[i],0);
 const project=v=>[960+panX+100*zoom*dot(v,right),540+panY-100*zoom*dot(v,up)];
 const a=zoom*right[0],b=-zoom*up[0],c=-zoom*right[1],d=zoom*up[1];
 const cameraMatrix=[a,b,c,d,960+panX-960*a-540*c,540+panY-960*b-540*d];
 const world3=(x,y)=>[(x-960)/100,(540-y)/100,0];
 function endpoint(n,other,output){
  if(profiles.has(n.id)){
   const pose=poses.get(n.id),port=profiles.get(n.id).ports[output?1:0];
   const offset=rotateX(rotateY(rotateZ(port.map(v=>v*pose.scale),pose.rotation[2]),pose.rotation[1]),pose.rotation[0]);
   return project(pose.position.map((v,i)=>v+offset[i]));
  }
  const v=visibleById.get(n.id),o=resolve(other).matrix;require(v);
  return project(world3(...edge(v,[o[4],o[5]])));
 }
 const connections=[];
 for(const n of graph.nodes)if(n.kind==="connector"){
  const p=props.get(n.id),from=nodes.get(p.from),to=nodes.get(p.to),a=resolve(from),b=resolve(to);
  if(!active(p,frame)||!a.visible||!b.visible)continue;
  const start=endpoint(from,to,true),end=endpoint(to,from,false);
  if(Math.hypot(end[0]-start[0],end[1]-start[1])<.01)continue;
  const phase=ease(((frame-(p.startFrame??0))*(p.speed??1)/60)%1,p.easing);
  connections.push({id:n.id,properties:p,start,end,point:[start[0]+(end[0]-start[0])*phase,start[1]+(end[1]-start[1])*phase],opacity:(p.opacity??1)*Math.min(a.opacity,b.opacity)});
 }
 return {visual,native3d,connections,cameraMatrix,camera:{position,right,up,back,zoom}};
}
