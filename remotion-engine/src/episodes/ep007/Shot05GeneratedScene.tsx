
import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
export const EP007_SHOT05_COMPOSITION='EP007-SHOT05-RSA-SCALE-V1-VISUAL';
export const EP007_SOURCE_SHA='7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104';
export const EP007_SHOT05_PREVIOUS_SOURCE='bfefc24ac2831558f87392a5fb5f33345ca7b1ea';
const IDS=['S05_B01','S05_B02','S05_B03','S05_B04','S05_B05','S05_B06','S05_B07','S05_B08','S05_B09'];
type Props={durationInFrames:number;cueFrames:Record<string,number>;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousLastFrameDataUri?:string};
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/;
const SHA=/^[a-f0-9]{64}$/;
const CY='#3BD7CF',OR='#F49A44',WHITE='#F2F7F9',AMBER='#F4CD82',QUIET='#96B7C7';
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const smooth=(v:number)=>{const a=clamp(v);return a*a*(3-2*a)};
function Panel({x,y,w,h,accent='#477489',orange=false,children}:{x:number;y:number;w:number;h:number;accent?:string;orange?:boolean;children:React.ReactNode}){
 return <g transform={`translate(${x} ${y})`}><rect x="3" y="9" width={w} height={h} rx="22" fill="#041A26" opacity=".65"/><rect width={w} height={h} rx="22" fill={orange?'url(#modulus)':'url(#panel)'} stroke={accent} strokeWidth="2.5"/><path d={`M18 7 H${w-18}`} stroke="#D0ECF3" strokeWidth="1.3" opacity=".2"/>{children}</g>
}
function Title({x,y,w,text,color=OR}:{x:number;y:number;w:number;text:string;color?:string}){
 return <g transform={`translate(${x} ${y})`}><rect x={-w/2} y="-39" width={w} height="78" rx="18" fill="#102936" stroke={color} strokeWidth="2.8"/><text y="13" fill={color} textAnchor="middle" fontSize="42" fontWeight="700">{text}</text></g>
}
function Rail({d,f,active,opacity=1,color=AMBER,reverse=false}:{d:string;f:number;active:number;opacity?:number;color?:string;reverse?:boolean}){
 return <g opacity={opacity}><path d={d} fill="none" stroke="#092331" strokeWidth="10" strokeLinecap="round" strokeLinejoin="round"/><path d={d} fill="none" stroke={color} strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" opacity={.55+.45*active}/><path d={d} fill="none" stroke="#FFF4D5" strokeWidth="3" strokeDasharray="12 48" strokeDashoffset={(reverse?1:-1)*f*2.7} strokeLinecap="round" opacity={active*.85}/></g>
}
function Node({x,y,w,h,text,opacity,active=0}:{x:number;y:number;w:number;h:number;text:string;opacity:number;active?:number}){
 return <g opacity={opacity}><Panel x={x} y={y-h/2} w={w} h={h} accent={active>.6?AMBER:'#487B91'}><text x={w/2} y={h/2+11} textAnchor="middle" fontSize={w>180?34:27} fontWeight="650" fill={WHITE}>{text}</text></Panel></g>
}
function Chip({x,y}:{x:number;y:number}){
 return <g transform={`translate(${x} ${y})`}><rect x="-24" y="-24" width="48" height="48" rx="7" fill="#1C4659" stroke="#9AB9C4" strokeWidth="2"/><rect x="-14" y="-14" width="28" height="28" rx="4" fill="#29677A" stroke={CY} strokeWidth="2"/>{[0,1,2,3].map(i=><path key={i} d={`M${-15+i*10} -24 v-7 M${-15+i*10} 24 v7 M-24 ${-15+i*10} h-7 M24 ${-15+i*10} h7`} stroke="#A8C3CB" strokeWidth="3" strokeLinecap="round"/>)}</g>
}
function Servers({x,y,f,active}:{x:number;y:number;f:number;active:number}){
 return <g transform={`translate(${x} ${y})`}>{[0,1,2].map(i=><g key={i} transform={`translate(0 ${i*20-30})`}><rect width="68" height="17" rx="4" fill="#416578" stroke="#8BACB8" strokeWidth="1.5"/><rect x="7" y="6" width="27" height="4" rx="2" fill="#183848"/>{[0,1,2].map(j=><circle key={j} cx={45+j*8} cy="8" r="2.8" fill={CY} opacity={.25+.75*active*(.5+.5*Math.sin(f*.14+i+j))}/>)}</g>)}</g>
}
export const Shot05GeneratedScene:React.FC<Props>=p=>{
 const f=useCurrentFrame(),v=useVideoConfig(),n=p.durationInFrames,c=p.cueFrames;
 if(v.width!==1920||v.height!==1080||v.fps!==30||v.durationInFrames!==n||!Number.isSafeInteger(n)||n<600||n>9000||p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==EP007_SOURCE_SHA||p.episodeKey!=='EP007'||p.shotKey!=='SHOT05'||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||!UUID.test(p.voiceTakeId??''))throw Error('EP007_SHOT05_EXACT_PRODUCTION_INPUT_REQUIRED');
 if(!c||Object.keys(c).length!==9||IDS.some((id,i)=>!Number.isSafeInteger(c[id])||c[id]<0||c[id]>=n||(i>0&&c[id]<=c[IDS[i-1]])))throw Error('EP007_SHOT05_REAL_CUE_CLOCK_REQUIRED');
 const prevFrames=p.previousFrameCount??0;
 if(!UUID.test(p.previousRenderId??'')||p.previousSourceCommit!==EP007_SHOT05_PREVIOUS_SOURCE||!Number.isSafeInteger(prevFrames)||prevFrames<600||prevFrames>9000||p.previousLastEncodedFrame!==prevFrames-1||!SHA.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,'))throw Error('EP007_SHOT05_ACTUAL_LOCKED_PREDECESSOR_REQUIRED');





 const [a,b,d,e,g,h,j,k,l]=IDS.map(id=>c[id]);
 const rise=(at:number,len=20)=>smooth((f-at)/Math.max(1,len));
 const fade=(at:number,len=20)=>1-rise(at,len);
 const seam=Math.min(32,Math.max(12,a+9)),seamOpacity=1-smooth(f/seam);
 const opening=rise(4,24),bits=rise(a,16),digits=rise(b,20);
 const password=rise(d,16)*fade(e,20),compute=rise(e,22);
 const difficulty=rise(g,22),methods=rise(h,22),hypothetical=rise(j,22),same=rise(k,20),payoff=rise(l,20);
 const earlyTree=rise(18,30),tree=rise(Math.min(e,b+20),36);
 const lateStart=Math.max(18,Math.min(e,b+20));
 const roots=[{y:222,label:'(2, n/2)',subs:['2 × …','…']},{y:362,label:'(3, n/3)',subs:['3 × …','…']},{y:502,label:'(5, n/5)',subs:['5 × …','…']},{y:642,label:'(7, n/7)',subs:['7 × …','…']},{y:782,label:'…',subs:['…','…']}];
 const work=0.28+0.52*(.5+.5*Math.sin(f*.065));
 const later=methods*(1-hypothetical*.4);
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 68% 7%,#244B5D 0%,#123443 48%,#071F30 100%)',fontFamily:AT_FONT,overflow:'hidden'}}>
 <svg width="1920" height="1080" viewBox="0 0 1920 1080">
 <defs>
 <linearGradient id="panel" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#285467"/><stop offset="1" stopColor="#133443"/></linearGradient>
 <linearGradient id="modulus" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#F4A13E"/><stop offset=".45" stopColor="#D47C23"/><stop offset="1" stopColor="#8B4818"/></linearGradient>
 <linearGradient id="header"><stop stopColor="#F8AF52"/><stop offset="1" stopColor="#E98828"/></linearGradient>
 </defs>
 <path d="M1590 0 H1920 V188Z" fill="#256875" opacity=".3"/><path d="M0 950 L232 1080 H0Z" fill="#236779" opacity=".26"/>
 <g opacity={opening}>
 <Title x={960} y={70} w={1120} text="Why RSA-2048 Is So Difficult to Break"/>
 <g opacity={opening}>
 <Panel x={72} y={309} w={423} h={382}>
 <rect x="26" y="24" width="371" height="77" rx="15" fill="url(#header)"/>
 <text x="211.5" y="76" fontSize="48" fill="#102735" textAnchor="middle" fontWeight="750">RSA-2048</text>
 <text x="211.5" y="174" textAnchor="middle" fontSize="54" fontWeight="750" fill={WHITE} opacity={bits}>2,048 bits</text>
 <rect x="26" y="206" width="371" height="60" rx="12" fill="#163A4D" stroke="#6095A8" strokeWidth="1.5" opacity={digits}/>
 <text x="211.5" y="246" fontSize="34" fill={WHITE} fontWeight="650" textAnchor="middle" opacity={digits}>Up to 617 digits</text>
 <g opacity={digits}><text x="211.5" y="309" fontSize="26" fontWeight="600" letterSpacing="2" textAnchor="middle" fill={QUIET}>2 4 8 1 7 3 6 5 …</text><text x="211.5" y="345" fontSize="26" textAnchor="middle" fill={QUIET}>… 9 2 6 4 8 1 3 7</text></g>
 <text x="211.5" y="177" textAnchor="middle" fontSize="48" fontWeight="700" fill={WHITE} opacity={1-bits}>Large modulus</text>
 </Panel>
 <Rail d="M495 500 H565" f={f} active={.8} color={CY}/>
 <path d="M548 490 L560 500 L548 510" fill="none" stroke={CY} strokeWidth="5" strokeLinecap="round" strokeLinejoin="round"/>
 <Panel x={565} y={381} w={350} h={238} accent="#FFD08B" orange>
 <text x="175" y="59" fontSize="39" textAnchor="middle" fill="#102735" fontWeight="750">Modulus (n)</text>
 <rect x="21" y="85" width="308" height="129" rx="17" fill="#723B18" opacity=".51"/>
 <text x="175" y="168" fontSize="59" fontWeight="750" textAnchor="middle" fill={WHITE}>n = p × q</text>
 </Panel>
 </g>
 <g opacity={earlyTree}>
 <text x="1470" y="151" fontSize="28" fill={AMBER} textAnchor="middle" fontWeight="650">Candidate checks (illustrative)</text>
 {roots.map((r,i)=>{
 const visible=rise(18+i*6,22);
 const branch=rise(lateStart+i*12,24);
 const active=compute*(.25+.65*(.5+.5*Math.sin(f*.075-i*1.6)))+(1-compute)*.35;
 const mid=946+i*12;
 return <g key={i} opacity={visible}>
 <Rail d={`M915 ${480+i*10} H${mid} Q${mid+14} ${480+i*10} ${mid+14} ${r.y} H1050`} f={f} active={active}/><path d={`M1038 ${r.y-7} L1049 ${r.y} L1038 ${r.y+7}`} fill="none" stroke={AMBER} strokeWidth="4" strokeLinecap="round" strokeLinejoin="round"/>
 <Node x={1050} y={r.y} w={230} h={78} text={r.label} opacity={1} active={active}/>
 {r.subs.map((sub,si)=>{
 const sy=r.y+(si===0?-37:37),alpha=Math.min(tree,branch);
 return <g key={si} opacity={alpha}>
 <Rail d={`M1280 ${r.y} H1302 Q1323 ${r.y} 1323 ${sy} H1372`} f={f} active={active*.9}/><path d={`M1360 ${sy-6} L1371 ${sy} L1360 ${sy+6}`} fill="none" stroke={AMBER} strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round"/>
 <Node x={1372} y={sy} w={165} h={57} text={sub} opacity={1} active={active*.7}/>
 <Rail d={`M1537 ${sy} H1602`} f={f} active={active*.8}/><path d={`M1590 ${sy-6} L1601 ${sy} L1590 ${sy+6}`} fill="none" stroke={AMBER} strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round"/>
 <Node x={1602} y={sy} w={139} h={57} text="…" opacity={1} active={active*.65}/>
 <text x="1784" y={sy+9} fill="#87AFC0" textAnchor="middle" fontSize="30" fontWeight="650">…</text>
 </g>})}
 </g>})}
 </g>
 <g opacity={password}><Panel x={72} y={755} w={843} h={102}><text x="30" y="43" fill={WHITE} fontWeight="650" fontSize="31">Short password</text><rect x="345" y="21" width="167" height="59" rx="12" fill="#102B38" stroke={CY} strokeWidth="1.5"/><text x="428" y="61" fill={WHITE} fontWeight="650" fontSize="33" textAnchor="middle">aB9k</text><text x="680" y="61" fill={QUIET} textAnchor="middle" fontSize="26">Different problem</text></Panel></g>
 <g opacity={compute*(1-methods)}>
 <Panel x={72} y={755} w={843} h={124}><Servers x={42} y={61} f={f} active={work}/><text x="144" y="49" fill={WHITE} fontSize="32" fontWeight="650">Classical factoring methods</text><text x="144" y="91" fill={AMBER} fontSize="29">{difficulty>.5?'Difficult, not impossible':'Enormous computational challenge'}</text></Panel>
 </g>
 <g opacity={methods}>
 <Panel x={72} y={743} w={398} h={144} accent={hypothetical>.5?OR:'#6594A5'}><Chip x={57} y={72}/><text x="112" y="54" fill={WHITE} fontSize="32" fontWeight="700">{hypothetical>.5?'Improved method':'Available methods'}</text><text x="112" y="94" fill={hypothetical>.5?OR:QUIET} fontSize="24">{hypothetical>.5?'HYPOTHETICAL':'Classical factoring'}</text></Panel>
 <Rail d="M470 815 H520" f={f} active={work} color={CY}/>
 <Panel x={520} y={743} w={395} h={144}><Servers x={25} y={72} f={f} active={later}/><text x="110" y="54" fill={WHITE} fontSize="31" fontWeight="700">Resources</text><text x="110" y="95" fill={AMBER} fontSize="22">{hypothetical>.5?'Cost could change':'High computational cost'}</text></Panel>
 </g>
 <g opacity={compute*(1-payoff)}><Rail d="M1741 819 H1768 V853 H1275" f={f} active={work} reverse={false} opacity={tree}/><text x="1515" y="893" fontSize="27" fill={QUIET} textAnchor="middle" fontWeight="600">Factors remain unresolved</text></g>
 <g opacity={same}><rect x="75" y="306" width="420" height="388" rx="24" fill="none" stroke={CY} strokeWidth="4"/><text x="283" y="724" fontSize="29" fontWeight="680" fill={CY} textAnchor="middle">Same number</text></g>
 <g opacity={payoff}><rect x="72" y="934" width="1776" height="84" rx="18" fill="#102F3D" stroke={OR} strokeWidth="2"/><text x="960" y="987" fill={WHITE} textAnchor="middle" fontWeight="680" fontSize="38">Same mathematics. Different ability to solve the problem.</text></g>
 </g>
 </svg>
 {seamOpacity>0&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080,opacity:seamOpacity,objectFit:'cover'}}/>}
 </AbsoluteFill>
};
