import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {EP001IPhoneShell} from './Shot01IPhone';
export const EP007_SHOT03_COMPOSITION='EP007-SHOT03-PUBLIC-KEY-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
const IDS=['S03_B01','S03_B02','S03_B03','S03_B04','S03_B05','S03_B06','S03_B07','S03_B08','S03_B09'];
type Props={durationInFrames:number;cueFrames:Record<string,number>;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousLastFrameDataUri?:string};
const CY='#68E4EF',OR='#FFAD67',VI='#B7A2FF',GREEN='#74E8B0',WHITE='#F1F6FF';
const clamp=(x:number)=>Math.max(0,Math.min(1,x));
const smooth=(x:number)=>{const a=clamp(x);return a*a*(3-2*a);};

type Point=[number,number];
function Mark({x=0,y=0,size=20,color=GREEN}:{x?:number;y?:number;size?:number;color?:string}){
 return <path d={`M${x-size*.42} ${y} l${size*.3} ${size*.31} ${size*.65} ${-size*.7}`} fill="none" stroke={color} strokeWidth={Math.max(3,size*.17)} strokeLinecap="round" strokeLinejoin="round"/>;
}
function TechnicalTerm({x,y,text,opacity=1,accent=OR}:{x:number;y:number;text:string;opacity?:number;accent?:string}){
 const w=Math.max(138,text.length*15+30);
 return <g transform={`translate(${x} ${y})`} opacity={opacity}><rect x={-w/2} y="-21" width={w} height="43" rx="8" fill="#171B24" stroke={accent} strokeWidth="1.5"/><text textAnchor="middle" y="9" fontSize="26" fontWeight="680" fill={accent}>{text}</text></g>;
}
function PlainLabel({x,y,text,opacity=1}:{x:number;y:number;text:string;opacity?:number}){
 return <text x={x} y={y} textAnchor="middle" fill={WHITE} fontSize="29" fontWeight="650" opacity={opacity}>{text}</text>;
}
function Rail({points,f,start,end,color=CY,opacity=1,active=true,step=22,travel=64,dashed=false}:{points:Point[];f:number;start:number;end:number;color?:string;opacity?:number;active?:boolean;step?:number;travel?:number;dashed?:boolean}){
 const rounded:Point[]=[points[0]];
 for(let i=1;i<points.length-1;i++){
  const a=points[i-1],b=points[i],c=points[i+1],ab=Math.hypot(b[0]-a[0],b[1]-a[1]),bc=Math.hypot(c[0]-b[0],c[1]-b[1]);
  const r=Math.min(13,ab*.30,bc*.30);
  if(r<.1){rounded.push(b);continue;}
  const entry:Point=[b[0]+(a[0]-b[0])*r/ab,b[1]+(a[1]-b[1])*r/ab],exit:Point=[b[0]+(c[0]-b[0])*r/bc,b[1]+(c[1]-b[1])*r/bc];
  for(let k=0;k<=8;k++){const u=k/8,v=1-u;rounded.push([v*v*entry[0]+2*v*u*b[0]+u*u*exit[0],v*v*entry[1]+2*v*u*b[1]+u*u*exit[1]]);}
 }
 rounded.push(points[points.length-1]);
 const lengths=rounded.slice(1).map((p,i)=>Math.hypot(p[0]-rounded[i][0],p[1]-rounded[i][1]));
 const total=lengths.reduce((a,b)=>a+b,0);
 const route=rounded.map((p,i)=>(i?'L':'M')+p[0]+' '+p[1]).join(' ');
 const sample=(distance:number):Point=>{let remain=Math.max(0,Math.min(total,distance));for(let i=0;i<lengths.length;i++){if(remain<=lengths[i]||i===lengths.length-1){const q=clamp(remain/Math.max(.001,lengths[i]));return [rounded[i][0]+(rounded[i+1][0]-rounded[i][0])*q,rounded[i][1]+(rounded[i+1][1]-rounded[i][1])*q];}remain-=lengths[i];}return rounded[rounded.length-1];};
 const count=Math.max(0,Math.floor((end-start-travel)/Math.max(1,step))+1);
 return <g opacity={opacity}>
 <path d={route} fill="none" stroke="#050D17" strokeWidth="9" strokeLinejoin="round" strokeLinecap="round" opacity=".8"/>
 <path d={route} fill="none" stroke={color} strokeWidth="8" opacity=".06" strokeLinejoin="round" strokeLinecap="round"/>
 <path d={route} fill="none" stroke={color} strokeWidth="1.7" opacity={active?.65:.22} strokeLinejoin="round" strokeLinecap="round" strokeDasharray={dashed?'9 10':undefined}/>
 {active&&Array.from({length:Math.min(count,300)},(_,i)=>{
 const depart=start+i*step,arrive=depart+travel;if(f<depart||f>arrive)return null;
 const p=clamp((f-depart)/travel),distance=p*total,head=sample(distance),before=sample(Math.max(0,distance-3)),after=sample(Math.min(total,distance+3)),angle=Math.atan2(after[1]-before[1],after[0]-before[0])*180/Math.PI;
 const o=Math.min(1,p*9,(1-p)*9);
 const tail=Array.from({length:14},(_,k)=>sample(Math.max(0,distance-k*Math.min(6,total/22))));
 return <g key={i} opacity={o}>
 {tail.slice(1).map((pt,k)=><path key={k} d={`M${tail[k][0]} ${tail[k][1]} L${pt[0]} ${pt[1]}`} stroke={color} strokeWidth={4.5-k*.22} opacity={.55*(1-k/14)**2} strokeLinecap="round"/>)}
 <g transform={`translate(${head[0]} ${head[1]}) rotate(${angle})`}>
 <ellipse cx="-3" rx="22" ry="9" fill={color} opacity=".10"/>
 <path d="M-19 -3.2 H-3 L3 -5.7 L13 0 L3 5.7 L-3 3.2 H-19 L-12 0Z" fill={color} opacity=".88"/>
 <path d="M-6 0 H10" stroke="#EAFBFF" strokeWidth="2.4" strokeLinecap="round"/>
 <path d="M-16 -2.6 L-12 0 L-16 2.6 M-23 -2.1 L-20 0 L-23 2.1" stroke={color} strokeWidth="1.6" fill="none" opacity=".8"/>
 </g></g>;})}
 </g>;
}
function Socket({x,y,color=CY}:{x:number;y:number;color?:string}){
 return <g transform={`translate(${x} ${y})`}><rect x="-7" y="-10" width="14" height="20" rx="3" fill="#112536" stroke={color} strokeWidth="1.8"/><path d="M-3 -5 H3 M-3 0 H3 M-3 5 H3" stroke={color} strokeWidth="1.1"/></g>;
}
function TlsHardware({f,started,verified,focus}:{f:number;started:number;verified:number;focus:number}){
 return <g transform="translate(1440 492)" opacity={focus}>
 <ellipse cx="153" cy="277" rx="170" ry="32" fill="#010710" opacity=".45"/>
 {Array.from({length:3},(_,i)=>{const y=i*73,live=f>=started,lit=live?(.4+.6*Math.pow(Math.sin((f-i*10)*.10),2)):.15;
 return <g key={i} transform={`translate(0 ${y})`}>
 <path d="M0 0 L40 -27 H285 L245 0Z" fill="url(#metalTop)" stroke="#66869D" strokeWidth="1.4"/>
 <path d="M245 0 L285 -27 V34 L245 61Z" fill="url(#metalSide)" stroke="#43637B" strokeWidth="1.4"/>
 <rect width="245" height="61" rx="5" fill="url(#rackFace)" stroke="#7491A8" strokeWidth="1.5"/>
 <rect x="14" y="12" width="74" height="37" rx="4" fill="#050E19" stroke="#30495C"/>
 <circle cx="27" cy="25" r="4" fill={f>=verified?GREEN:CY} opacity={lit}/><path d="M39 21 H75 M39 30 H67" stroke={CY} strokeWidth="2" opacity={lit}/>
 {Array.from({length:10},(_,q)=><rect key={q} x={101+q*12} y="14" width="5" height="33" rx="1.5" fill="#101C28" stroke="#577489" strokeWidth=".75"/>)}
 <circle cx="231" cy="30" r="3" fill={GREEN} opacity={lit}/></g>;})}
 <PlainLabel x={127} y={265} text="TLS endpoint"/>
 </g>;
}
function BankInterface({f,openAt,verifiedAt}:{f:number;openAt:number;verifiedAt:number}){
 const open=smooth((f-openAt)/15),ready=smooth((f-verifiedAt)/23),tap=smooth((f-openAt+7)/20),progress=clamp((f-openAt)/Math.max(1,verifiedAt-openAt));
 const transactions=[['↗','Coffee shop','− $ 5.80'],['↓','Salary','+ $ 2,450.00'],['↗','Groceries','− $ 42.30']];
 return <div style={{position:'absolute',inset:0,overflow:'hidden',background:'linear-gradient(165deg,#112B43,#081827 58%,#06121F)',fontWeight:600,color:WHITE}}>
 <div style={{position:'absolute',left:19,right:19,top:28,display:'flex',justifyContent:'space-between',alignItems:'center'}}><div style={{fontSize:35,letterSpacing:-1.6,fontWeight:800}}>nova<span style={{color:CY}}>.</span></div><div style={{width:43,height:43,borderRadius:22,border:'1px solid #68A0C2',background:'#16354D',display:'flex',alignItems:'center',justifyContent:'center',fontSize:21}}>JD</div></div>
 <div style={{position:'absolute',inset:'108px 19px 0',opacity:1-open,transform:`translateY(${-18*open}px)`}}>
 <div style={{fontSize:45,lineHeight:1.08,fontWeight:780,letterSpacing:-2}}>Your money.<br/>Your control.</div><div style={{fontSize:20,color:CY,marginTop:23}}>Personal banking</div>
 <div style={{marginTop:64,height:166,borderRadius:24,background:'linear-gradient(145deg,#2F7088,#173C64 70%)',padding:22,boxSizing:'border-box',boxShadow:'0 15px 32px #020911',position:'relative',overflow:'hidden'}}><div style={{fontSize:24}}>nova. debit</div><div style={{position:'absolute',right:22,top:24,width:43,height:30,borderRadius:6,background:'linear-gradient(135deg,#D3D7B5,#857D52)'}}/><div style={{fontSize:28,position:'absolute',bottom:22}}>••••  8241</div></div>
 <div style={{position:'relative',marginTop:53,height:66,borderRadius:20,display:'flex',alignItems:'center',justifyContent:'center',fontSize:24,background:CY,color:'#09202B',fontWeight:800,transform:`scale(${1-.04*Math.sin(tap*Math.PI)})`}}>Open account<div style={{position:'absolute',width:60+tap*55,height:60+tap*55,borderRadius:'50%',border:'3px solid #E1FCFF',opacity:Math.sin(tap*Math.PI)*.8}}/></div>
 </div>
 <div style={{position:'absolute',left:19,right:19,top:107,opacity:open*(1-ready),transform:`translateY(${18*(1-open)}px)`}}>
 <div style={{fontSize:36,fontWeight:760,lineHeight:1.12}}>Opening your account</div>
 <div style={{marginTop:48,display:'flex',alignItems:'center',gap:15}}><svg width="48" height="54" viewBox="0 0 48 54"><path d="M24 3 L43 11 V27 Q43 43 24 51 Q5 43 5 27 V11Z" fill="#153C50" stroke={CY} strokeWidth="2.5"/><path d="M16 25 v-5 a8 8 0 0 1 16 0 v5 M13 25 H35 V39 H13Z" stroke={CY} strokeWidth="2.5" fill="none"/></svg><div style={{fontSize:24,color:CY}}>Secure connection</div></div>
 <div style={{height:6,background:'#22455D',borderRadius:3,marginTop:24}}><div style={{height:6,width:`${progress*100}%`,background:CY,borderRadius:3,boxShadow:'0 0 10px #68E4EF'}}/></div>
 {['Connecting to server','Verifying identity','Opening session'].map((label,i)=><div key={label} style={{display:'flex',alignItems:'center',gap:10,marginTop:25,fontSize:19,color:WHITE,opacity:progress>i*.32?1:.27}}><div style={{width:22,height:22,borderRadius:11,border:'1.5px solid '+CY,display:'flex',alignItems:'center',justifyContent:'center',fontSize:17,color:CY}}>{progress>(i+1)/3?'✓':i+1}</div>{label}</div>)}
 </div>
 <div style={{position:'absolute',left:19,right:19,top:104,opacity:ready,transform:`translateY(${20*(1-ready)}px)`}}>
 <div style={{display:'flex',alignItems:'center',gap:9,fontSize:21,color:GREEN}}><span style={{fontSize:25}}>✓</span> Secure session</div>
 <div style={{marginTop:20,fontSize:23}}>Total balance</div><div style={{fontSize:43,letterSpacing:-1.6,fontWeight:760,marginTop:5}}>$ 4,820.40</div>
 <div style={{height:92,marginTop:12,position:'relative'}}><svg width="100%" height="92" viewBox="0 0 370 114"><defs><linearGradient id="bankGraph" x1="0" y1="0" x2="0" y2="1"><stop stopColor={CY} stopOpacity=".23"/><stop offset="1" stopColor={CY} stopOpacity="0"/></linearGradient><clipPath id="bankGraphReveal"><rect width={370*ready} height="114"/></clipPath></defs><g clipPath="url(#bankGraphReveal)"><path d="M0 93 C45 82 54 100 85 76 S130 89 158 54 S203 79 231 43 S285 60 313 24 S343 39 370 10 V114 H0Z" fill="url(#bankGraph)"/><path d="M0 93 C45 82 54 100 85 76 S130 89 158 54 S203 79 231 43 S285 60 313 24 S343 39 370 10" fill="none" stroke={CY} strokeWidth="3.5" strokeLinecap="round"/></g></svg></div>
 <div style={{display:'flex',gap:12,marginTop:14}}>{['↑  Send','↓  Receive'].map(label=><div key={label} style={{flex:1,borderRadius:15,padding:'11px 0',textAlign:'center',background:'#17394E',fontSize:23,color:CY}}>{label}</div>)}</div>
 <div style={{fontSize:26,fontWeight:700,marginTop:18}}>Recent activity</div>
 {transactions.map(([icon,name,value],i)=>{const p=smooth((f-verifiedAt-i*7)/18);return <div key={name} style={{height:55,display:'flex',alignItems:'center',gap:8,borderBottom:'1px solid #224052',opacity:p,transform:`translateY(${10*(1-p)}px)`}}><div style={{width:31,height:31,borderRadius:10,background:'#193C53',display:'flex',alignItems:'center',justifyContent:'center',color:CY,fontSize:25}}>{icon}</div><span style={{flex:1,fontSize:17,whiteSpace:'nowrap'}}>{name}</span><span style={{fontSize:17,fontWeight:650,whiteSpace:'nowrap',color:value.startsWith('+')?GREEN:WHITE}}>{value}</span></div>;})}
 </div>
 <div style={{position:'absolute',bottom:12,left:12,right:12,height:49,display:'flex',alignItems:'center',justifyContent:'space-around',background:'#0C2335',borderRadius:14,opacity:ready}}>
 {['⌂ Home','↔ Activity','◉ Cards'].map((label,i)=><span key={label} style={{fontSize:15,color:i===0?CY:WHITE}}>{label}</span>)}</div>
 </div>;
}

function RoundedPacket({x,y,opaque=false,color=CY,scale=1,opacity=1,full=true}:{x:number;y:number;opaque?:boolean;color?:string;scale?:number;opacity?:number;full?:boolean}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
  <path d="M-78 -29 L-65 -41 H80 L67 -29Z" fill="#466A80" stroke={color} strokeWidth="1.4"/>
  <path d="M67 -29 L80 -41 V16 L67 28Z" fill="#17344A" stroke={color} strokeWidth="1.4"/>
  <rect x="-78" y="-29" width="145" height="57" rx="7" fill={opaque?'#102C42':'#172B39'} stroke={color} strokeWidth="1.8"/>
  {opaque?<g>{Array.from({length:5},(_,i)=><g key={i}>{Array.from({length:14},(_,j)=><rect key={j} x={-65+j*8.5} y={-20+i*9} width={4.7} height="5" rx="1" fill={(i*7+j*3)%5<2?'#99EAF3':color} opacity={.35+((i*3+j*5)%7)*.09}/>)}</g>)}</g>:<><text x="-5" y="-6" fill={WHITE} fontSize={full?17:15} textAnchor="middle" fontWeight="650">Payment:</text><text x="-5" y="17" textAnchor="middle" fill={color} fontSize="22" fontWeight="720">$250</text></>}
 </g>;
}

export const EP007_SHOT03_PREVIOUS_SOURCE='c75e250899ecf8d6963bada1ea57a972d6b4ced5';
const GOLD='#F5C45B',MUTED='#6C8CA3';
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;

const lerp=(a:number,b:number,t:number)=>a+(b-a)*t;
function routePoint(points:Point[],t:number):Point{
 const distances=points.slice(1).map((p,i)=>Math.hypot(p[0]-points[i][0],p[1]-points[i][1]));
 let d=clamp(t)*distances.reduce((a,b)=>a+b,0);
 for(let i=0;i<distances.length;i++){
  if(d<=distances[i]||i===distances.length-1){const u=clamp(d/Math.max(.001,distances[i]));return [lerp(points[i][0],points[i+1][0],u),lerp(points[i][1],points[i+1][1],u)];}
  d-=distances[i];
 }
 return points[points.length-1];
}
function roundedRoute(points:Point[]){
 let d='M'+points[0].join(' ');
 for(let i=1;i<points.length-1;i++){
  const a=points[i-1],b=points[i],c=points[i+1],ab=Math.hypot(b[0]-a[0],b[1]-a[1]),bc=Math.hypot(c[0]-b[0],c[1]-b[1]),r=Math.min(14,ab*.4,bc*.4);
  const x=b[0]+(a[0]-b[0])*r/Math.max(1,ab),y=b[1]+(a[1]-b[1])*r/Math.max(1,ab);
  const ex=b[0]+(c[0]-b[0])*r/Math.max(1,bc),ey=b[1]+(c[1]-b[1])*r/Math.max(1,bc);
  d+=' L'+x+' '+y+' Q'+b.join(' ')+' '+ex+' '+ey;
 }
 return d+' L'+points[points.length-1].join(' ');
}
function SignalPipe({points,f,active,opacity=1,color=CY,flow=1}:{points:Point[];f:number;active:number;opacity?:number;color?:string;flow?:number}){
 const d=roundedRoute(points);
 return <g opacity={opacity}>
 <path d={d} transform="translate(0 5)" fill="none" stroke="#01070E" strokeWidth="17" strokeLinecap="round" strokeLinejoin="round" opacity=".52"/>
 <path d={d} fill="none" stroke="#526A7A" strokeWidth="15" strokeLinecap="round" strokeLinejoin="round"/>
 <path d={d} fill="none" stroke="#102534" strokeWidth="11" strokeLinecap="round" strokeLinejoin="round"/>
 <path d={d} fill="none" stroke={color} strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" opacity={.19+.45*active}/>
 <path d={d} fill="none" stroke={color} strokeWidth="4" strokeDasharray="9 51" strokeDashoffset={-f*2.7*flow} strokeLinecap="round" opacity={active*.75}/>
 </g>;
}
function Label({x,y,w,text,color=CY,opacity=1}:{x:number;y:number;w:number;text:string;color?:string;opacity?:number}){
 return <g transform={`translate(${x} ${y})`} opacity={opacity}>
 <rect x={-w/2} y="-21" width={w} height="42" rx="8" fill="#101D29" stroke={color} strokeWidth="1.5"/>
 <text y="8" textAnchor="middle" fill={WHITE} fontSize="24" fontWeight="650">{text}</text>
 </g>;
}
function MetalKey({x=0,y=0,scale=1,color=CY,secret=false}:{x?:number;y?:number;scale?:number;color?:string;secret?:boolean}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`}>
 <path d="M-9 -10 H49 V12 H40 V23 H27 V12 H17 V20 H6 V12 H-9 A24 24 0 1 1 -9 -10Z" transform="translate(3 4)" fill="#06131C" opacity=".65"/>
 <path d="M-9 -10 H49 V12 H40 V23 H27 V12 H17 V20 H6 V12 H-9 A24 24 0 1 1 -9 -10Z" fill={secret?'url(#goldMetal)':'url(#cyanMetal)'} stroke={color} strokeWidth="1.5"/>
 <circle cx="-29" cy="0" r="10.5" fill="#132B38" stroke={color} strokeWidth="1.5"/>
 <path d="M-7 11 H46" stroke="#F0F7F9" strokeWidth="1.6" opacity=".65"/>
 </g>;
}
function LockGlyph({x=0,y=0,scale=1,closed=0,color=CY,opacity=1}:{x?:number;y?:number;scale?:number;closed?:number;color?:string;opacity?:number}){
 const q=clamp(closed);
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
 <g transform={`translate(${8*(1-q)} ${-6*(1-q)}) rotate(${-25*(1-q)} -17 -7)`}>
 <path d="M-17 1 V-16 A17 17 0 0 1 17 -16 V1" stroke="#061420" strokeWidth="10" strokeLinecap="round" fill="none"/>
 <path d="M-17 1 V-16 A17 17 0 0 1 17 -16 V1" stroke={color} strokeWidth="6" strokeLinecap="round" fill="none"/>
 </g>
 <rect x="-25" y="-1" width="50" height="38" rx="9" fill="#0C2635" stroke={color} strokeWidth="2.6"/>
 <path d="M-21 7 H21" stroke="#E1F7FF" opacity=".2" strokeWidth="1.3"/>
 <circle cy="13" r="4.8" fill={color}/><path d="M-2.8 15 H2.8 L4 25 H-4Z" fill={color}/>
 </g>;
}
function BankFacade({opacity}:{opacity:number}){
 return <g opacity={opacity}>
 <path d="M1190 206 L1520 91 L1838 206 V500 H1190Z" fill="url(#bankBack)" stroke="#4F6576" strokeWidth="1.8"/>
 <path d="M1180 202 L1520 78 L1848 202 L1838 225 L1520 113 L1190 225Z" fill="url(#bankStone)" stroke="#8495A1" strokeWidth="1.5"/>
 <path d="M1190 225 H1838 V500 H1190Z" fill="#102331"/>
 {Array.from({length:6},(_,i)=><g key={i}>
 <rect x={1210+i*101} y="246" width="73" height="248" rx="1" fill="url(#bankGlass)" stroke="#47606E" strokeWidth="1.2"/>
 <path d={`M${1246+i*101} 248 V494 M${1210+i*101} 322 H${1283+i*101}`} stroke="#A8A89B" strokeWidth="1.3" opacity=".33"/>
 <path d={`M${1198+i*107} 226 H${1217+i*107} V502 H${1198+i*107}Z`} fill="url(#bankStone)" stroke="#405766"/>
 </g>)}
 <path d="M1190 500 H1838" stroke="#5C717D" strokeWidth="2"/>
 <g transform="translate(1520 139)" fill="none" stroke="#C9B89A" strokeWidth="2.5">
 <path d="M-20 1 L0 -10 L20 1Z M-18 5 H18 M-19 20 H19 M-22 24 H22 M-13 6 V18 M0 6 V18 M13 6 V18"/>
 </g>
 <text x="1520" y="194" fill="#E0D3BA" fontSize="30" fontWeight="700" letterSpacing="5" textAnchor="middle">BANK</text>
 </g>;
}
function Enclosure({x,y,w,h,accent=CY,children}:{x:number;y:number;w:number;h:number;accent?:string;children:React.ReactNode}){
 const d=18;
 return <g transform={`translate(${x} ${y})`}>
 <ellipse cx={w*.5} cy={h+7} rx={w*.48} ry="13" fill="#01070D" opacity=".38"/>
 <path d={`M0 16 Q0 0 18 0 H${w-16} L${w+3} -${d} H34 Q14 -${d} 0 16Z`} fill="url(#caseTop)" stroke="#899BA7" strokeWidth="1.3"/>
 <path d={`M${w-16} 0 L${w+3} -${d} Q${w+19} -${d} ${w+19} 1 V${h-19} Q${w+19} ${h-7} ${w} ${h} L${w-16} ${h}Z`} fill="url(#caseSide)" stroke="#657E8C" strokeWidth="1.2"/>
 <rect width={w} height={h} rx="19" fill="url(#caseFace)" stroke="#8497A4" strokeWidth="1.8"/>
 <rect x="7" y="7" width={w-14} height={h-14} rx="14" fill="#182B38" stroke="#344C5D" strokeWidth="1.5"/>
 <path d={`M19 11 H${w-19}`} stroke="#C3D0D5" strokeWidth="1.5" opacity=".36"/>
 <path d={`M${w*.23} ${h-9} H${w*.77}`} stroke={accent} strokeWidth="3" strokeLinecap="round" opacity=".68"/>
 {children}
 </g>;
}
function PublicKeyModule({f,visible,active}:{f:number;visible:number;active:number}){
 return <g opacity={visible}>
 <Enclosure x={1240} y={293} w={222} h={184}>
 <rect x="17" y="18" width="188" height="123" rx="14" fill="url(#screenGlass)" stroke="#5B8190" strokeWidth="1.5"/>
 <ellipse cx="111" cy="80" rx="66" ry="49" fill="#0C2332" stroke="#335667" strokeWidth="1.5"/>
 <MetalKey x={111} y={77} scale={1.04}/>
 <path d="M27 29 H195" stroke="#D3E5E8" opacity=".17" strokeWidth="2"/>
 {Array.from({length:5},(_,i)=><rect key={i} x={37+i*32} y="155" width="23" height="5" rx="2.5" fill={CY} opacity={.18+.65*active*Math.sin((f-i*6)*.13)**2}/>)}
 <circle cx="19" cy="158" r="3" fill={GREEN}/>
 </Enclosure>
 <Socket x={1240} y={447}/>
 <Label x={1351} y={256} w={192} text="Public key"/>
 </g>;
}
function PrivateKeyVault({f,visible,protectedState,working}:{f:number;visible:number;protectedState:number;working:number}){
 return <g opacity={visible}>
 <Enclosure x={1580} y={293} w={222} h={184} accent={GOLD}>
 <rect x="15" y="13" width="192" height="158" rx="12" fill="url(#vaultDoor)" stroke="#788A94" strokeWidth="1.6"/>
 <circle cx="103" cy="91" r="70" fill="url(#caseSide)" stroke="#9DA7A9" strokeWidth="3"/>
 <circle cx="103" cy="91" r="59" fill="#15242D" stroke="#9C8255" strokeWidth="2.8"/>
 <circle cx="103" cy="91" r="51" fill="url(#vaultGlass)" stroke={GOLD} strokeWidth="1.4"/>
 <MetalKey x={103} y={90} scale={.93} color={GOLD} secret/>
 {Array.from({length:6},(_,i)=>{const a=i*Math.PI/3;return <circle key={i} cx={103+65*Math.cos(a)} cy={91+65*Math.sin(a)} r="3.1" fill="#AEB8BB"/>})}
 <g opacity={protectedState}><rect x="184" y="33" width="10" height="34" rx="3" fill="url(#caseTop)" stroke="#A8B5BD"/><rect x="184" y="115" width="10" height="34" rx="3" fill="url(#caseTop)" stroke="#A8B5BD"/><path d="M189 64 V119" stroke="#B2BDC0" strokeWidth="4"/></g>
 <circle cx="181" cy="155" r="4" fill={GREEN} opacity={.6+.4*working*Math.sin(f*.14)**2}/>
 </Enclosure>
 <Label x={1691} y={256} w={192} text="Private key" color={GOLD}/>
 <text x="1691" y="507" textAnchor="middle" fontSize="21" fontWeight="650" fill={GOLD} opacity={protectedState}>Never shared</text>
 </g>;
}
function Recipient({x,y,f,received,analogy}:{x:number;y:number;f:number;received:number;analogy:number}){
 return <g transform={`translate(${x} ${y})`} opacity={received}>
 <circle cx="-25" cy="-26" r="15" fill="url(#caseTop)" stroke="#91A6B1" strokeWidth="1.3"/>
 <path d="M-50 13 V1 Q-50 -10 -25 -10 Q0 -10 0 1 V13Z" fill="url(#caseFace)" stroke="#708B9C"/>
 <circle cx="17" cy="-33" r="20" fill="url(#caseTop)" stroke="#A7BBC5" strokeWidth="1.3"/>
 <path d="M-14 13 V-1 Q-14 -14 17 -14 Q48 -14 48 -1 V13Z" fill="url(#caseFace)" stroke="#8EA2B1" strokeWidth="1.3"/>
 <g transform={`translate(39 ${-53+Math.sin(f*.08)*1.5})`}><g opacity={1-analogy}><MetalKey scale={.37}/></g><LockGlyph scale={.42} closed={0} opacity={analogy}/></g>
 <circle cy="25" r="5" fill={CY}/>
 </g>;
}
function KeyToken({x,y,opacity,analogy=0}:{x:number;y:number;opacity:number;analogy?:number}){
 return <g transform={`translate(${x} ${y})`} opacity={opacity}>
 <rect x="-41" y="-23" width="82" height="46" rx="11" fill="url(#screenGlass)" stroke={CY} strokeWidth="1.6"/>
 <g opacity={1-analogy}><MetalKey scale={.57}/></g>
 <LockGlyph scale={.53} opacity={analogy} closed={0}/>
 </g>;
}
function CryptoAppliance({x,y,f,visible,activity,progress,decode=false}:{x:number;y:number;f:number;visible:number;activity:number;progress:number;decode?:boolean}){
 const accent=decode?GOLD:CY;
 return <g opacity={visible}>
 <Enclosure x={x-105} y={y-110} w={210} h={220} accent={accent}>
 <rect x="17" y="17" width="176" height="137" rx="12" fill="url(#screenGlass)" stroke="#527180" strokeWidth="1.4"/>
 <circle cx="105" cy="82" r="50" fill="#0E2635" stroke="#426174" strokeWidth="1.5"/>
 <circle cx="105" cy="82" r="44" stroke={accent} strokeWidth="2.7" fill="none" opacity={.22+.55*activity} strokeDasharray="14 8" strokeDashoffset={-f*1.1*activity}/>
 <LockGlyph x={105} y={80} scale={1.18} closed={decode?1-progress:progress} color={accent}/>
 {Array.from({length:8},(_,i)=><rect key={i} x={27+i*20} y="139" width="14" height="4.5" rx="2" fill={accent} opacity={i/8<=progress ? .82 : .13}/>)}
 <rect x="17" y="165" width="176" height="35" rx="6" fill="#111F2A" stroke="#526B79"/>
 <text x="105" y="189" textAnchor="middle" fill={WHITE} fontSize="24" fontWeight="650">{decode?'Decrypt':'Encrypt'}</text>
 </Enclosure>
 <Socket x={x-105} y={y} color={accent}/><Socket x={x+124} y={y} color={accent}/>
 {!decode&&<Socket x={x} y={y-110} color={CY}/>}
 </g>;
}
function PaymentCapsule({x,y,f,cipher,opacity,scale,closed,security}:{x:number;y:number;f:number;cipher:number;opacity:number;scale:number;closed:number;security:number}){
 return <g transform={`translate(${x} ${y}) scale(${scale})`} opacity={opacity}>
 <ellipse cy="68" rx="102" ry="10" fill="#020911" opacity=".35"/>
 <rect x="-108" y="-55" width="216" height="110" rx="24" fill="url(#capsuleRim)" stroke="#8EA4AE" strokeWidth="1.7"/>
 <rect x="-100" y="-48" width="200" height="96" rx="19" fill="url(#screenGlass)" stroke={CY} strokeWidth="1.6"/>
 <path d="M-75 -43 H74" stroke="#D1E6EA" strokeWidth="2" opacity=".48" strokeLinecap="round"/>
 <path d="M-102 -30 V30 M102 -30 V30" stroke="#C4CFD1" strokeWidth="3.4" opacity=".68" strokeLinecap="round"/>
 <g opacity={1-cipher}>
 <g transform="translate(-65 -7)" fill="none" stroke={CY} strokeWidth="2.5" strokeLinejoin="round">
 <rect x="-18" y="-7" width="37" height="26" rx="4"/><path d="M-13 -7 L12 -20 L18 -12 L-1 -7 M-18 2 H19 M-12 12 H-2"/>
 </g>
 <text x="28" y="-8" fontSize="21" fill={WHITE} fontWeight="650" textAnchor="middle">Payment</text>
 <text x="28" y="24" fontSize="32" fill={WHITE} fontWeight="750" textAnchor="middle">$250</text>
 </g>
 <g opacity={cipher}>{Array.from({length:40},(_,i)=><rect key={i} x={-85+i%10*12} y={-27+Math.floor(i/10)*15} width="6" height="6" rx="1" fill={CY} opacity={.22+.57*((i*7+Math.floor(f/7))%11)/10}/>)}</g>
 <g transform="translate(67 0)" opacity={security*cipher}><LockGlyph scale={.73} closed={closed}/></g>
 <g opacity={security*(1-cipher)}><circle cx="-64" cy="-10" r="25" fill="#112E3C" stroke={CY} strokeWidth="1.3"/><LockGlyph x={-64} y={-12} scale={.55} closed={closed}/></g>
 {Array.from({length:10},(_,i)=><rect key={i} x={-77+i*15.3} y="36" width="10" height="3.5" rx="1.7" fill={CY} opacity={.2+.65*Math.sin((f-i*5)*.11)**2}/>)}
 <path d="M-94 -24 V24" stroke={CY} strokeWidth="2.5" opacity={.6+.2*Math.sin(f*.13)}/>
 <path d="M-77 42 H60" stroke="#688896" strokeWidth="1.5" opacity=".25"/><path d={`M${-77+(f%42)/42*121} 42 h16`} stroke={CY} strokeWidth="2" strokeLinecap="round" opacity=".85"/>
 </g>;
}
export const Shot03GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT03'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!UUID.test(p.voiceTakeId??''))throw Error('EP007_SHOT03_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT03_REAL_CUE_CLOCK_REQUIRED');
 const prevFrames=p.previousFrameCount??0;
 if(!UUID.test(p.previousRenderId??'')||p.previousSourceCommit!==EP007_SHOT03_PREVIOUS_SOURCE||!Number.isSafeInteger(prevFrames)||prevFrames<600||prevFrames>9000||p.previousLastEncodedFrame!==prevFrames-1||!SHA.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT03_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');



 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=18)=>smooth((f-at)/Math.max(1,len));
 const fade=(at:number,len=18)=>1-rise(at,len);
 const seam=Math.min(32,Math.max(12,a+9)),seamOpacity=1-smooth(f/seam);
 const reveal=rise(a,22),bank=rise(b,24),keys=rise(d,24),copies=rise(e,18),protectedState=rise(g,22),analogy=rise(h,20);
 const phase=f+prevFrames;
 const copyPath:Point[]=[[1240,447],[1130,447],[1130,416],[825,416],[825,522]];
 const branchA:Point[]=[[1240,447],[1130,447],[1130,416],[560,416],[560,321]];
 const branchB:Point[]=[[1240,447],[1130,447],[1130,416],[1000,416],[1000,321]];
 const distributionFrames=Math.max(1,Math.min(76,g-e));
 const distributionDone=rise(e+distributionFrames,12);
 const analogyCopyProgress=smooth((f-h)/Math.max(1,Math.min(40,j-h)));
 const distributeActive=copies*fade(j,18);
 const sendAt=j+Math.max(1,Math.floor((k-j)*.37)),arrive=Math.max(sendAt+1,k);
 const encrypt=smooth((f-j)/Math.max(1,sendAt-j));
 const transit=smooth((f-sendAt)/Math.max(1,arrive-sendAt));
 const recover=smooth((f-arrive)/Math.max(1,Math.min(40,l-arrive)));
 const final=rise(l,16);
 const packetX=f<j?lerp(470,566,smooth((f-a)/Math.max(1,Math.min(96,b-a)))):f<sendAt?lerp(566,969,encrypt):f<arrive?lerp(969,1480,transit):lerp(1480,1740,recover);
 const packetY=655;
 const cipher=smooth((encrypt-.32)/.43)*(1-recover);
 const lockClosed=encrypt*(1-recover);
 const gateActivity=rise(j,8)*fade(sendAt,14);
 const privateActivity=rise(k,9)*fade(Math.min(l,k+55),24);
 const receiverVisible=rise(j,22);
 const scale=1-.34*Math.sin(Math.PI*encrypt)**2-.31*Math.sin(Math.PI*recover)**2;
 const cameraKeys=rise(d,32)*fade(e,32),cameraClient=rise(h,30)*fade(sendAt,30),cameraBank=rise(k,28)*fade(l,30);
 const zoom=1+.025*cameraKeys+.025*cameraClient+.025*cameraBank;
 const cameraX=960+26*cameraKeys-22*cameraClient+30*cameraBank;
 const cameraY=540-18*cameraKeys+12*cameraClient+12*cameraBank;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 63% 47%,#112B40 0%,#091827 46%,#040B15 82%)',fontFamily:AT_FONT,color:WHITE,overflow:'hidden'}}>
 <div style={{position:'absolute',inset:0,transformOrigin:'0 0',transform:`translate(${960-cameraX*zoom}px,${540-cameraY*zoom}px) scale(${zoom})`}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0}}>
 <defs>

 <linearGradient id="metalTop" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#92A9B9"/><stop offset=".32" stopColor="#45667E"/><stop offset="1" stopColor="#152C40"/></linearGradient>
 <linearGradient id="metalSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#2B4B62"/><stop offset="1" stopColor="#081421"/></linearGradient>
 <linearGradient id="rackFace" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#3B536B"/><stop offset=".09" stopColor="#1F3348"/><stop offset=".88" stopColor="#15283A"/><stop offset="1" stopColor="#273B50"/></linearGradient>
 <linearGradient id="chipFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#243B51"/><stop offset=".7" stopColor="#111E2C"/><stop offset="1" stopColor="#183144"/></linearGradient>
 <linearGradient id="cyanMetal" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#D0FDFF"/><stop offset=".25" stopColor="#72DCE8"/><stop offset="1" stopColor="#227F9C"/></linearGradient>
 <linearGradient id="goldMetal" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#FFF1C2"/><stop offset=".3" stopColor="#EAC16B"/><stop offset="1" stopColor="#A47731"/></linearGradient>
 <linearGradient id="lockFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#4A849F"/><stop offset=".4" stopColor="#234D66"/><stop offset="1" stopColor="#133247"/></linearGradient>

 <linearGradient id="caseTop" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#C3CED3"/><stop offset=".22" stopColor="#788B99"/><stop offset=".65" stopColor="#536A7B"/><stop offset="1" stopColor="#2C4353"/></linearGradient>
 <linearGradient id="caseSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#576B79"/><stop offset=".45" stopColor="#2C414F"/><stop offset="1" stopColor="#182934"/></linearGradient>
 <linearGradient id="caseFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#8A9CA7"/><stop offset=".08" stopColor="#475E6D"/><stop offset=".58" stopColor="#263B49"/><stop offset="1" stopColor="#344B5A"/></linearGradient>
 <linearGradient id="screenGlass" x1="0" y1="0" x2=".8" y2="1"><stop stopColor="#234858"/><stop offset=".36" stopColor="#102D3B"/><stop offset="1" stopColor="#0A1B28"/></linearGradient>
 <linearGradient id="vaultDoor" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#405562"/><stop offset=".55" stopColor="#263943"/><stop offset="1" stopColor="#182730"/></linearGradient>
 <radialGradient id="vaultGlass"><stop stopColor="#30404A"/><stop offset=".8" stopColor="#172630"/><stop offset="1" stopColor="#101D25"/></radialGradient>
 <linearGradient id="capsuleRim" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#D0DBDF"/><stop offset=".12" stopColor="#567584"/><stop offset=".55" stopColor="#293F4C"/><stop offset=".92" stopColor="#9EAEB6"/><stop offset="1" stopColor="#49616F"/></linearGradient>
 <linearGradient id="bankStone" x1="0" y1="0" x2="1" y2="0"><stop stopColor="#2D4353"/><stop offset=".38" stopColor="#61717A"/><stop offset="1" stopColor="#283C4A"/></linearGradient>
 <linearGradient id="bankBack" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#354C5B"/><stop offset="1" stopColor="#132633"/></linearGradient>
 <linearGradient id="bankGlass" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#31434A"/><stop offset=".48" stopColor="#22323A"/><stop offset="1" stopColor="#695643"/></linearGradient>
 </defs>
 {Array.from({length:15},(_,i)=><path key={i} d={`M${i*190-370} 1080 L${960+(i-7)*44} 505`} stroke="#7993A6" strokeWidth="1" opacity=".035"/>)}
 {[780,880,1020].map(y=><path key={y} d={`M0 ${y} H1920`} stroke="#718FA0" opacity=".042"/>)}
 <g opacity={1-bank}>
 <Rail points={[[428,588],[566,588],[566,652],[1386,652],[1386,580],[1440,580]]} f={phase} start={prevFrames-40} end={prevFrames+60} travel={40} step={25} color={CY}/>
 <Rail points={[[1440,661],[1410,661],[1410,704],[540,704],[540,659],[428,659]]} f={phase} start={prevFrames-40} end={prevFrames+60} travel={40} step={25} color={GREEN}/>
 <TlsHardware f={phase} started={0} verified={0} focus={1}/>
 </g>
 <BankFacade opacity={bank*.85}/>
 <g opacity={copies}>
 <SignalPipe points={copyPath} f={f} active={distributeActive} flow={1}/>
 <SignalPipe points={branchA} f={f} active={distributeActive} flow={1}/>
 <SignalPipe points={branchB} f={f} active={distributeActive} flow={1}/>
 <Recipient x={560} y={296} f={f} received={distributionDone} analogy={analogy}/>
 <Recipient x={1000} y={296} f={f} received={distributionDone} analogy={analogy}/>
 {[copyPath,branchA,branchB].map((path,i)=>{const stagger=Math.floor(distributionFrames*.14*i),localProgress=clamp((f-e-stagger)/Math.max(1,distributionFrames-stagger));const [x,y]=routePoint(path,localProgress);return <KeyToken key={i} x={x} y={y} opacity={f>=e+stagger&&localProgress<1?1:0}/>})}
 <SignalPipe points={[[825,522],[825,545]]} f={f} active={distributionDone*fade(j,18)} opacity={distributionDone}/>
 <KeyToken x={825} y={522} opacity={distributionDone*(1-analogyCopyProgress)} analogy={analogy}/>
 <KeyToken x={lerp(825,566,analogyCopyProgress)} y={lerp(522,596,analogyCopyProgress)} opacity={analogy*fade(j,14)*(analogyCopyProgress<1?1:0)} analogy={1}/>
 <text x="780" y="223" textAnchor="middle" fill={CY} fontSize="24" fontWeight="650" opacity={fade(h,24)}>Safe to share</text>
 </g>
 <g opacity={keys}>
 <PublicKeyModule f={f} visible={1} active={distributeActive}/>
 <PrivateKeyVault f={f} visible={1} protectedState={protectedState} working={privateActivity}/>
 <path d="M1483 367 H1566" stroke={VI} strokeWidth="2" strokeDasharray="5 6" opacity={fade(e,25)}/>
 <text x="1525" y="540" textAnchor="middle" fontSize="23" fontWeight="640" fill={VI} opacity={fade(e,22)}>Mathematically linked</text>
 </g>
 <g opacity={reveal}>
 <SignalPipe points={[[428,655],[720,655]]} f={f} color={VI} active={reveal*fade(j,16)}/>
 <SignalPipe points={[[949,655],[1375,655]]} f={f} color={CY} opacity={rise(d,16)} active={rise(sendAt,7)*fade(arrive,12)}/>
 <SignalPipe points={[[1604,655],[1740,655]]} f={f} color={GREEN} opacity={receiverVisible} active={recover}/>
 <Socket x={428} y={655}/>
 </g>
 <g opacity={receiverVisible}>
 <path d="M1780 477 V530 H1588 V545" stroke="#6B7880" strokeWidth="9" fill="none" strokeLinejoin="round"/>
 <path d="M1780 477 V530 H1588 V545" stroke={GOLD} strokeWidth="2.5" fill="none" strokeLinejoin="round" opacity={.2+.6*privateActivity}/>
 </g>
 <CryptoAppliance x={825} y={655} f={f} visible={rise(d,20)} activity={gateActivity} progress={encrypt}/>
 <CryptoAppliance x={1480} y={655} f={f} visible={receiverVisible} activity={privateActivity} progress={recover} decode/>
 <PaymentCapsule x={packetX} y={packetY} f={f} cipher={cipher} closed={lockClosed} security={Math.max(reveal*fade(d,20),rise(h+Math.max(1,Math.min(40,j-h)),10))} opacity={reveal} scale={scale}/>
 <Label x={Math.max(1050,Math.min(1260,packetX))} y={755} w={166} text="Ciphertext" color={OR} opacity={rise(sendAt,10)*fade(arrive,12)}/>
 <g opacity={recover}><Mark x={1720} y={757} size={24}/><text x="1740" y="794" fill={GREEN} fontSize="22" fontWeight="650" textAnchor="middle">Recovered</text></g>
 <g opacity={final}>
 <text x="735" y="921" textAnchor="middle" fontSize="32" fill={CY} fontWeight="700">Public key encrypts.</text>
 <text x="1490" y="921" textAnchor="middle" fontSize="32" fill={GOLD} fontWeight="700">Private key decrypts.</text>
 </g>
 </svg>
 <EP001IPhoneShell frame={phase} placement={{position:'absolute',left:125,top:190,width:432,height:900,transform:'scale(.70)',transformOrigin:'top left'}}>
 <BankInterface f={phase} openAt={0} verifiedAt={0}/>
 </EP001IPhoneShell>
 </div>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>;
};
