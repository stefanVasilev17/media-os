// Trusted, data-only worker contract. Never import or execute model-supplied source.
const kinds=new Set(['group','asset','container','text','connector','animation','camera']);
const common=['x','y','z','width','height','scale','rotationX','rotationY','rotationZ','opacity','startFrame','endFrame'];
const material=['color','secondaryColor','gradient','roughness','metalness','emissive','lightIntensity'];
const typography=['text','fontSize','fontWeight','alignment','fontFamily'];
const allowed={group:common,asset:[...common,...material,'label','activity'],container:[...common,...material,...typography],text:[...common,...material,...typography],
 connector:['from','to','color','width','speed','packet','easing','label','startFrame','endFrame','opacity'],animation:['target','property','keyframes','easing','cue','startFrame','endFrame'],
 camera:['x','y','z','rotationX','rotationY','rotationZ','zoom','fov','startFrame','endFrame']};
const animatable=['x','y','z','scale','rotationX','rotationY','rotationZ','opacity','zoom'];
const easings=['linear','easeIn','easeOut','easeInOut'];
const visual=k=>['group','asset','container','text'].includes(k);
const fail=()=>{throw new Error('UNIVERSAL_SCENE_GRAPH_INVALID');};
const require=v=>{if(!v)fail();};
const plain=v=>v!==null&&typeof v==='object'&&!Array.isArray(v)&&Object.getPrototypeOf(v)===Object.prototype;
const id=v=>typeof v==='string'&&/^[A-Za-z][A-Za-z0-9_-]{0,63}$/.test(v)&&!/[\r\n\u2028\u2029]/.test(v);
const uuid=v=>typeof v==='string'&&v.length===36&&/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(v);
const hash=(v,n)=>typeof v==='string'&&v.length===n&&/^[a-f0-9]+$/.test(v);
const color=v=>typeof v==='string'&&v.length===7&&/^#[a-fA-F0-9]{6}$/.test(v);
const text=(v,max)=>typeof v==='string'&&v.length<=max&&v.trim().length>0&&!/[\x00-\x1f\x7f]/.test(v);
const num=(v,min,max)=>require(typeof v==='number'&&Number.isFinite(v)&&v>=min&&v<=max);
const int=(v,min,max)=>{num(v,min,max);require(Number.isInteger(v));};
const keys=(v,required,optional=[])=>{require(plain(v)&&required.every(k=>Object.hasOwn(v,k))&&Object.keys(v).every(k=>required.includes(k)||optional.includes(k)));};
const boundedArray=(v,min,max)=>require(Array.isArray(v)&&v.length>=min&&v.length<=max);
function bound(v,depth,budget){
 require(depth<=9&&--budget.left>=0);
 if(v===null)return;
 if(typeof v==='string'){require(v.length<=512);budget.left-=v.length;require(budget.left>=0);return;}
 if(typeof v==='number'){require(Number.isFinite(v));return;}
 if(Array.isArray(v)){require(v.length<=512);for(const x of v)bound(x,depth+1,budget);return;}
 require(plain(v)&&Object.keys(v).length<=40);
 for(const [k,x] of Object.entries(v)){bound(k,depth+1,budget);bound(x,depth+1,budget);}
}
function animatedNumber(v,k){
 if(k==='opacity')num(v,0,1);else if(k==='scale'||k==='zoom')num(v,.05,20);
 else if(['rotationX','rotationY','rotationZ'].includes(k))num(v,-6.284,6.284);else num(v,-4096,4096);
}
function validateProperties(node,graph){
 const p=node.properties;require(plain(p)&&Object.keys(p).length<=40);
 for(const [k,v] of Object.entries(p)){
  require(allowed[node.kind].includes(k));
  switch(k){
   case 'x':case 'y':case 'z':case 'scale':case 'zoom':case 'rotationX':case 'rotationY':case 'rotationZ':case 'opacity':animatedNumber(v,k);break;
   case 'width':case 'height':num(v,1,4096);break;
   case 'roughness':case 'metalness':case 'activity':num(v,0,1);break;
   case 'lightIntensity':num(v,0,10);break;
   case 'fov':num(v,10,120);break;
   case 'speed':num(v,.1,10);break;
   case 'fontSize':num(v,8,200);break;
   case 'fontWeight':num(v,100,900);break;
   case 'color':case 'secondaryColor':case 'emissive':require(color(v));break;
   case 'gradient':boundedArray(v,2,4);require(v.every(color));break;
   case 'text':case 'label':require(text(v,300));break;
   case 'alignment':require(['left','center','right'].includes(v));break;
   case 'fontFamily':require(['Manrope','Inter','monospace'].includes(v));break;
   case 'packet':require(['request','response','proof','none'].includes(v));break;
   case 'easing':require(easings.includes(v));break;
   case 'from':case 'to':case 'target':require(id(v));break;
   case 'property':require(animatable.includes(v));break;
   case 'cue':require(graph.cueIds.includes(v));break;
   case 'startFrame':case 'endFrame':int(v,0,graph.frames-1);break;
   case 'keyframes':{
    boundedArray(v,2,128);require(animatable.includes(p.property));let last=-1;
    for(const kf of v){keys(kf,['frame','value']);int(kf.frame,0,graph.frames-1);require(kf.frame>last);last=kf.frame;animatedNumber(kf.value,p.property);}
    break;
   }
   default:fail();
  }
 }
 if(Object.hasOwn(p,'startFrame')&&Object.hasOwn(p,'endFrame'))require(p.startFrame<=p.endFrame);
 if(node.kind==='text')require(Object.hasOwn(p,'text'));
 if(node.kind==='connector')require(Object.hasOwn(p,'from')&&Object.hasOwn(p,'to')&&p.from!==p.to);
 if(node.kind==='animation')require(['target','property','keyframes'].every(k=>Object.hasOwn(p,k)));
}
/** Caller must independently resolve exact asset pins from the immutable, trusted Worker bundle. */
export function validateUniversalGraph(graph,trustedAsset){
 require(typeof trustedAsset==='function');bound(graph,0,{left:262144});
 keys(graph,['version','shot','voiceSha256','frames','cueIds','nodes'],['parentVersion']);
 require(uuid(graph.version)&&uuid(graph.shot)&&(graph.parentVersion==null||uuid(graph.parentVersion))&&graph.parentVersion!==graph.version&&hash(graph.voiceSha256,64));
 int(graph.frames,1,108000);boundedArray(graph.cueIds,0,512);require(graph.cueIds.every(v=>text(v,128))&&new Set(graph.cueIds).size===graph.cueIds.length);
 boundedArray(graph.nodes,0,128);const nodes=new Map();let cameras=0;
 for(const node of graph.nodes){
  keys(node,['id','kind','properties'],['parent','asset']);require(id(node.id)&&kinds.has(node.kind)&&!nodes.has(node.id));nodes.set(node.id,node);
  if(node.kind==='camera')require(++cameras<=1);
  if(node.kind==='asset'){
   keys(node.asset,['id','blobSha']);require(typeof node.asset.id==='string'&&/^[A-Za-z0-9_-]+@[A-Za-z0-9._-]+$/.test(node.asset.id)&&!/[\r\n\u2028\u2029]/.test(node.asset.id)&&hash(node.asset.blobSha,40)&&trustedAsset(node.asset)===true);
  }else require(node.asset==null);
  validateProperties(node,graph);
 }
 for(const node of nodes.values()){
  if(node.parent!=null){require(id(node.parent)&&visual(node.kind)&&nodes.get(node.parent)?.kind==='group');const visited=new Set();let cursor=node;
   while(cursor.parent!=null){require(!visited.has(cursor.id));visited.add(cursor.id);cursor=nodes.get(cursor.parent);require(cursor!=null);}
  }
  if(node.kind==='connector')for(const endpoint of ['from','to'])require(visual(nodes.get(node.properties[endpoint])?.kind));
  if(node.kind==='animation'){const target=nodes.get(node.properties.target);require(target&&allowed[target.kind].includes(node.properties.property));}
 }
 // Budget the same fully populated wire shape emitted by the Java codec.
 bound({...graph,parentVersion:graph.parentVersion??null,nodes:graph.nodes.map(n=>({...n,parent:n.parent??null,asset:n.asset??null}))},0,{left:262144});
 return graph;
}

/** Strict transport parser; reject duplicate decoded object keys before trusting JSON.parse output. */
export function parseUniversalGraph(raw,trustedAsset){
 require(typeof raw==='string'&&new TextEncoder().encode(raw).byteLength<=1048576);
 let graph;try{graph=JSON.parse(raw);}catch{fail();}
 const stack=[];
 for(let i=0;i<raw.length;i++){
  const c=raw[i];
  if(c==='{'||c==='['){require(stack.length<12);stack.push(c==='{'?new Set():null);}
  else if(c==='}'||c===']')stack.pop();
  else if(c==='"'){
   const start=i++;
   while(i<raw.length&&raw[i]!=='"'){if(raw[i]==='\\')i++;i++;}
   let next=i+1;while(next<raw.length&&/[ \t\n\r]/.test(raw[next]))next++;
   if(raw[next]===':'){
    const keys=stack.at(-1),key=JSON.parse(raw.slice(start,i+1));
    require(keys instanceof Set&&!keys.has(key));keys.add(key);
   }
  }
 }
 return validateUniversalGraph(graph,trustedAsset);
}
