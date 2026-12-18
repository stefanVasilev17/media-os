// Isolated V3 reusable catalog, not the production factory catalog.
export const ASSETS={
 'enterprise-server@3':{title:'Enterprise compute',kind:'server',width:2.9,height:1.55,depth:1.1,ports:['left','right'],detail:'Machined chassis · hot-swap drive bays'},
 'network-gateway@3':{title:'Network gateway',kind:'gateway',width:2.9,height:1.35,depth:.95,ports:['left','right'],detail:'Dual uplinks · recessed Ethernet ports'},
 'traffic-router@3':{title:'Traffic router',kind:'router',width:2.5,height:1.35,depth:1.05,ports:['left','right'],detail:'Multi-path appliance · semantic routing state'},
 'client-laptop@3':{title:'Client device',kind:'client',width:2.65,height:2.15,depth:1.55,ports:['right'],detail:'Anodized enclosure · glass display'},
 'mail-service@3':{title:'Mail service',kind:'service',width:2.2,height:2.15,depth:1.1,ports:['left'],detail:'Logical service · dimensional envelope glyph'}
} as const;
export type AssetId=keyof typeof ASSETS;
export type Status='healthy'|'degraded'|'recovering'|'offline';
export const IDS=Object.keys(ASSETS) as AssetId[];
export const STATUS_COLORS:Record<Status,string>={healthy:'#71e2b2',degraded:'#ff795e',recovering:'#f5c476',offline:'#4f6069'};
export const W=1920,H=1080,FPS=30;
export const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export const ease=(v:number)=>{const t=clamp(v);return t*t*t*(t*(t*6-15)+10)};
export const ramp=(f:number,a:number,b:number)=>ease((f-a)/(b-a));
export const camera=(f:number)=>{const focus=ramp(f,70,145)*(1-ramp(f,204,290));return {scale:1+.018*focus,x:8*focus,y:-6*focus}};
export const fleet=[{id:'A',x:1030,y:315},{id:'B',x:1030,y:535},{id:'C',x:1030,y:755}] as const;
export type Point={x:number;y:number};
export const labels=[{x:100,y:590,w:260,h:50},{x:410,y:640,w:260,h:44},...fleet.map(n=>({x:n.x-150,y:n.y+74,w:300,h:38})),{x:1500,y:640,w:280,h:44}];
export const lines=[
 {id:'client',a:{x:335,y:535},b:{x:385,y:535},c:{x:395,y:535},d:{x:435,y:535}},
 ...fleet.flatMap(n=>[
  {id:'in-'+n.id,a:{x:665,y:535},b:{x:755,y:535},c:{x:785,y:n.y},d:{x:875,y:n.y}},
  {id:'out-'+n.id,a:{x:1185,y:n.y},b:{x:1330,y:n.y},c:{x:1360,y:535},d:{x:1505,y:535}}
 ])];
export function curve(p:typeof lines[number],t:number):Point{const u=1-t;return{x:u*u*u*p.a.x+3*u*u*t*p.b.x+3*u*t*t*p.c.x+t*t*t*p.d.x,y:u*u*u*p.a.y+3*u*u*t*p.b.y+3*u*t*t*p.c.y+t*t*t*p.d.y}}
export function metrics(f:number){const stress=ramp(f,85,155)*(1-ramp(f,219,292));const demand=43+75*stress+6*Math.sin(f/21)*stress;const served=Math.min(demand,100-35*stress+15*ramp(f,219,270)*stress);return {stress,demand,served,capacity:100}}
export function state(f:number){const m=metrics(f);const chart=ramp(f,205,235)*(1-ramp(f,292,330));return {...m,chart,architecture:1-chart,focus:camera(f),status:(f<105?'healthy':f<230?'degraded':f<300?'recovering':'healthy') as Status}}
export const PERFORMANCE={maxStillMs:12000,maxPreviewMs:180000,maxTriangles:600000,maxDrawCalls:1800} as const;
