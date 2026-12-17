// Frame-addressable, synthetic benchmark. No incident claims or production traffic.
export const WIDTH=1920,HEIGHT=1080,FPS=30,FRAMES=360;
export const clamp=(n:number)=>Math.max(0,Math.min(1,n));
export const smooth=(n:number)=>{const t=clamp(n);return t*t*t*(t*(t*6-15)+10);};
export const ramp=(f:number,a:number,b:number)=>smooth((f-a)/(b-a));
export const nodes=[{id:'A',x:820,y:450},{id:'B',x:1090,y:450},{id:'C',x:1360,y:450}] as const;
export type ServerStatus='healthy'|'degraded'|'recovering';
export const CAPACITY=100;
export function metrics(f:number){
 const overload=ramp(f,92,155)*(1-ramp(f,220,292));
 const recovery=ramp(f,214,278);
 const demand=43+73*overload+9*Math.sin(f/21)*overload;
 const served=Math.min(demand,100-35*overload+18*recovery*overload);
 return {demand,served,capacity:CAPACITY,overload,recovery};
}
export function state(f:number){
 if(!Number.isFinite(f)||f<0||f>=FRAMES)throw Error('FRAME_OUTSIDE_BENCHMARK');
 const m=metrics(f);
 return {...m,frame:f,focus:ramp(f,76,145)*(1-ramp(f,205,290)),chart:ramp(f,36,72),
  statuses:nodes.map((n,i):ServerStatus=>i!==1?'healthy':f<105?'healthy':f<230?'degraded':f<300?'recovering':'healthy'),
  stress:nodes.map((n,i)=>i===1?m.overload:i===2?m.overload*.55:0),
  progress:f/(FRAMES-1)};
}
export type Pt={x:number;y:number};
export function cubic(a:Pt,b:Pt,c:Pt,d:Pt,t:number):Pt{
 const u=1-t;return{x:u*u*u*a.x+3*u*u*t*b.x+3*u*t*t*c.x+t*t*t*d.x,y:u*u*u*a.y+3*u*u*t*b.y+3*u*t*t*c.y+t*t*t*d.y};
}
export function paths(){
 return nodes.flatMap(n=>[
  {id:'in-'+n.id,a:{x:510,y:430},b:{x:625,y:430},c:{x:n.x-170,y:355},d:{x:n.x,y:355}},
  {id:'out-'+n.id,a:{x:n.x,y:545},b:{x:n.x,y:618},c:{x:1580,y:618},d:{x:1655,y:460}}
 ]);
}
export function packetPhase(f:number,index:number){return ((f+index*29)%126)/126;}
