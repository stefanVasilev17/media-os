// SHOT02 V2: separate measured hardware, label, explanation and footer regions.
import {Euler,Matrix4,OrthographicCamera,Quaternion,Vector3} from 'three';
export type Vec=[number,number,number];
export type Pose={position:Vec;rotation:Vec;scale:number;alpha:number};
export type Camera={x:number;y:number;zoom:number};
export type Bounds={left:number;top:number;right:number;bottom:number};
export const HEADER:Bounds={left:96,top:66,right:1824,bottom:222};
export const FOOTER:Bounds={left:84,top:908,right:1836,bottom:1004};
export const PANELS:Bounds={left:104,top:662,right:1816,bottom:878};
export const COMPARISON:Bounds={left:104,top:686,right:1816,bottom:878};
export const RSA_BADGE:Bounds={left:80,top:432,right:620,bottom:752};
export function motionEase(n:number){const x=Math.max(0,Math.min(1,n));return x*x*(3-2*x);}
// Deterministic, cue-relative entry and exit; short intervals fit both ramps.
export function motionWindow(frame:number,start:number,end:number,enter=16,exit=12){
 if(frame<start||frame>=end)return 0;
 const span=Math.max(1,end-start-1),a=Math.max(1,Math.min(enter,Math.floor(span/2))),b=Math.max(1,Math.min(exit,Math.floor(span/2)));
 return motionEase((frame-start)/a)*(exit===0?1:motionEase((end-1-frame)/b));
}
export function presentationFor(frame:number,t:{duration:number;detailFrames:Record<string,number>}){
 const d=t.detailFrames,chipPhase=frame>=d.chip;
 const approved=frame>=d.decision&&frame<d.questions;
 const ends=[d.account,d.terminal,d.acquiring,d.decision,d.failure,d.questions,d.declined,d.settlement,d.chip,t.duration];
 const end=ends.find(e=>e>frame)??t.duration;
 const passed=ends.filter(e=>e<=frame),start=passed.length?passed[passed.length-1]:0;
 const footerOpacity=motionWindow(frame,start,end,12,8);
 const titleOpacity=motionWindow(frame,start,end,12,end===t.duration?0:8);
 const settlementOpacity=motionWindow(frame,d.settlement,d.chip,18,14);
 const approvalMotion=motionWindow(frame,d.decision,d.questions,16,12);
 const boundaryMotion=motionWindow(frame,d.failure,d.questions,16,12);
 const authenticationMotion=motionWindow(frame,d.genuine,d.settlement,18,12);
 const authorizationMotion=motionWindow(frame,d.allow,d.settlement,18,12);
 const outcomeMotion=motionWindow(frame,d.declined,d.settlement,14,12);
 const rsaMotion=motionWindow(frame,d.rsa,t.duration,18,0);
 const responseMotion=motionEase((frame-d.decision)/18);
 const portMotion=motionEase((frame-d.provider)/14);
 return {chipPhase,approved,footerOpacity,titleOpacity,settlementOpacity,approvalMotion,boundaryMotion,authenticationMotion,authorizationMotion,outcomeMotion,rsaMotion,responseMotion,portMotion};
}
export const BOUNDARY_BADGE:Bounds={left:568,top:744,right:1302,bottom:820};
export const APPROVED_BADGE:Bounds={left:1450,top:724,right:1816,bottom:796};
export const CHIP_BOUNDS:Bounds={left:660,top:246,right:1840,bottom:890};
const mix=(a:number,b:number,t:number)=>a+(b-a)*t;
export const clamp=(n:number,a:number,b:number)=>Math.max(a,Math.min(b,n));
export function makePose(x:number,y:number,z:number,scale:number,alpha=1,rotation:Vec=[-.025,-.10,0]):Pose{
 return {position:[x,y,z],rotation,scale:scale*Math.max(.015,Math.sqrt(Math.max(0,alpha))),alpha};
}
export function cameraFor(s:Camera){
 const c=new OrthographicCamera(-960,960,540,-540,.1,100);
 c.position.set(s.x+4.9,s.y+3.45,22);c.zoom=s.zoom;c.lookAt(s.x,s.y,0);c.updateProjectionMatrix();c.updateMatrixWorld(true);return c;
}
export function project(p:Vec,c:OrthographicCamera){const v=new Vector3(...p).project(c);return {x:(v.x+1)*960,y:(1-v.y)*540};}
type Box={min:Vec;max:Vec};
const BOXES:Box[]=[
 {min:[-1.52,-2.53,-1.10],max:[1.53,2.13,.66]},
 {min:[-3.00,-2.04,-1.19],max:[3.00,1.81,1.05]},
 {min:[-1.57,-2.10,-1.02],max:[1.57,1.86,.94]},
 {min:[-1.80,-1.50,-1.02],max:[1.80,1.29,.94]},
 {min:[-1.57,-2.10,-1.02],max:[1.57,1.86,.94]}
];
const CARD_BOX:Box={min:[-1.77,-1.11,-.06],max:[1.77,1.11,.18]};
function corners(p:Pose,b:Box):Vec[]{
 const m=new Matrix4().compose(new Vector3(...p.position),new Quaternion().setFromEuler(new Euler(...p.rotation)),new Vector3(p.scale,p.scale,p.scale));
 const points:Vec[]=[];for(const x of [b.min[0],b.max[0]])for(const y of [b.min[1],b.max[1]])for(const z of [b.min[2],b.max[2]])points.push(new Vector3(x,y,z).applyMatrix4(m).toArray());return points;
}
function bounds(points:Vec[],c:OrthographicCamera):Bounds{
 const a=points.map(p=>project(p,c));return {left:Math.min(...a.map(p=>p.x)),right:Math.max(...a.map(p=>p.x)),top:Math.min(...a.map(p=>p.y)),bottom:Math.max(...a.map(p=>p.y))};
}
function fit(points:Vec[],r:Bounds,maxZoom=400):Camera{
 const c=cameraFor({x:0,y:0,zoom:1}),b=bounds(points,c);
 const zoom=Math.min(maxZoom,(r.right-r.left)/(b.right-b.left),(r.bottom-r.top)/(b.bottom-b.top));
 const dx=(b.left+b.right)/2-960-((r.left+r.right)/2-960)/zoom;
 const dy=(b.top+b.bottom)/2-540-((r.top+r.bottom)/2-540)/zoom;
 // Translation in world XY changes screen positions by the same orthographic linear transform.
 const px=project([1,0,0],c),py=project([0,1,0],c),o=project([0,0,0],c);
 const a=px.x-o.x,bb=py.x-o.x,cc=px.y-o.y,dd=py.y-o.y,det=a*dd-bb*cc;
 return {x:(dx*dd-bb*dy)/det,y:(a*dy-dx*cc)/det,zoom};
}
export const overlaps=(a:Bounds,b:Bounds,pad=0)=>a.left<b.right+pad&&a.right>b.left-pad&&a.top<b.bottom+pad&&a.bottom>b.top-pad;
export function inside(a:Bounds,b:Bounds,pad=0){return a.left>=b.left+pad&&a.right<=b.right-pad&&a.top>=b.top+pad&&a.bottom<=b.bottom-pad;}
type State={widen:number;opening:number;compact:number;macro:number;nodeReveal:number[];labels:boolean[];comparison:boolean;settlement:boolean;decision:boolean;focus:string};
export function shot02Layout(s:State){
 const w=s.widen,c=s.compact;
 const terminal=makePose(mix(-4.20,-9.45,w),mix(-.17,-.04,w),.25,mix(1.03,.82,w),1,[-.08,-.22,.008]);
 const provider=makePose(mix(3.46,-4.75,w),mix(-.30,-.86,w),0,mix(1,.49,w),1,[-.025,-.10,0]);
 const final=[makePose(.02,-.10,0,.78),makePose(4.75,-.46,0,.78),makePose(9.45,.21,0,.78)];
 const nodes=final.map((p,i)=>makePose(p.position[0],p.position[1],p.position[2],p.scale,s.nodeReveal[i+2],p.rotation));
 const objects=[terminal,provider,...nodes];
 // Reserve the entire corridor progressively before the next participants are introduced.
 const virtual=[terminal,provider,...final.map(p=>({...p,position:[mix(provider.position[0],p.position[0],w),mix(provider.position[1],p.position[1],w),p.position[2]] as Vec}))];
 const rect={left:138,top:246,right:1782,bottom:mix(595,540,c)};
 const target=fit(virtual.flatMap((p,i)=>corners(p,BOXES[i])),rect,112);
 const opening=Math.min(1,s.opening*1.8);
 const camera={x:mix(.32,target.x,opening),y:mix(.24,target.y,opening),zoom:mix(112,target.zoom,opening)};
 const cam=cameraFor(camera),hardware=objects.map((p,i)=>bounds(corners(p,BOXES[i]),cam));
 const visible=objects.map((p,i)=>p.alpha>.8&&s.opening>=1&&(i<2||s.labels[i])&&s.macro<.08);
 const base=Math.max(...hardware.map(b=>b.bottom))+37;
 const labelBoxes=hardware.map((b,i)=>{
  const center=(b.left+b.right)/2;
  const width=i===1&&!s.labels[1]?310:244;
  return {left:center-width/2,right:center+width/2,top:base-28,bottom:base+8};
 });
 const card=makePose(0,0,0,1,1,[-.025,-.105,.018]);
 const cardCamera=fit(corners(card,CARD_BOX),CHIP_BOUNDS,400);
 const cardBounds=bounds(corners(card,CARD_BOX),cameraFor(cardCamera));
 const chipBox:Box={min:[-1.36,-.13,.11],max:[-.68,.45,.18]};
 const chipBounds=bounds(corners(card,chipBox),cameraFor(cardCamera));
 const callout:Bounds={left:cardBounds.right-385,right:cardBounds.right-85,top:(chipBounds.top+chipBounds.bottom)/2-37,bottom:(chipBounds.top+chipBounds.bottom)/2+37};
 return {camera,objects,hardware,visible,labelBoxes,base,card,cardCamera,cardBounds,chipBounds,callout};
}
// Used by native smoke and by the actual scene. Bounds are conservative projections of real geometry.
export function layoutViolations(s:State,l=shot02Layout(s)):string[]{
 const out:string[]=[];
 if(s.opening>=1&&s.macro<.08){
  const active=l.labelBoxes.filter((_,i)=>l.visible[i]);
  for(let i=0;i<active.length;i++){
   const a=active[i];if(!inside(a,{left:50,top:222,right:1870,bottom:656}))out.push('label outside safe row');
   if(l.hardware.some((h,j)=>l.objects[j].alpha>.8&&overlaps(h,a,3)))out.push('label/hardware collision');
   if(active.slice(i+1).some(b=>overlaps(a,b,3)))out.push('label/label collision');
   if(s.comparison||s.settlement){if(overlaps(a,PANELS,4))out.push('label/panel collision');}
   else{
    if(s.decision&&overlaps(a,APPROVED_BADGE,4))out.push('label/approved collision');
    if(s.focus==='boundary'&&overlaps(a,BOUNDARY_BADGE,4))out.push('label/boundary collision');
   }
  }
  for(let i=0;i<l.hardware.length;i++)if(l.objects[i].alpha>.8&&l.hardware[i].top<HEADER.bottom+3)out.push('hardware/header collision');
 }
 if(s.macro>0.6){
  if(!inside(l.cardBounds,{left:80,top:HEADER.bottom+5,right:1840,bottom:FOOTER.top-10}))out.push('card/header or footer collision');
  if(overlaps(l.chipBounds,l.callout,12)||!inside(l.callout,l.cardBounds,10))out.push('chip callout collision');
  if(overlaps(l.cardBounds,RSA_BADGE,12)||overlaps(l.callout,RSA_BADGE,12)||overlaps(FOOTER,RSA_BADGE,12))out.push('RSA badge collision');
 }
 return out;
}
